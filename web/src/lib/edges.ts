/**
 * Finding a receipt in a camera photo and straightening it, in the browser and without OpenCV: the paper is the
 * largest bright area of a small grey copy (Otsu's threshold after a blur), its corners are the extreme points of that
 * area along the two diagonals, and the straightened picture samples the photo through the homography from the
 * corners to a rectangle. Pure functions on pixel arrays, so they are tested without a browser.
 */

export interface Point {
  x: number;
  y: number;
}

/** Corners in order: top left, top right, bottom right, bottom left. */
export type Quad = [Point, Point, Point, Point];

/** A grey picture: one byte a pixel, row by row. */
export interface Grey {
  data: Uint8Array;
  width: number;
  height: number;
}

/** Rec. 601 luma of RGBA pixels. */
export function toGrey(rgba: Uint8ClampedArray, width: number, height: number): Grey {
  const data = new Uint8Array(width * height);
  for (let i = 0; i < data.length; i++) {
    const r = rgba[i * 4] ?? 0;
    const g = rgba[i * 4 + 1] ?? 0;
    const b = rgba[i * 4 + 2] ?? 0;
    data[i] = (r * 299 + g * 587 + b * 114) / 1000;
  }
  return { data, width, height };
}

/** A box blur of the given radius, done as two passes. */
export function blur({ data, width, height }: Grey, radius: number): Grey {
  const pass = (source: Uint8Array, horizontal: boolean): Uint8Array => {
    const out = new Uint8Array(source.length);
    const outer = horizontal ? height : width;
    const inner = horizontal ? width : height;
    for (let o = 0; o < outer; o++) {
      let sum = 0;
      let count = 0;
      const at = (i: number) => (horizontal ? o * width + i : i * width + o);
      for (let i = 0; i < Math.min(radius, inner); i++) {
        sum += source[at(i)] ?? 0;
        count++;
      }
      for (let i = 0; i < inner; i++) {
        const add = i + radius;
        if (add < inner) {
          sum += source[at(add)] ?? 0;
          count++;
        }
        const drop = i - radius - 1;
        if (drop >= 0) {
          sum -= source[at(drop)] ?? 0;
          count--;
        }
        out[at(i)] = Math.round(sum / count);
      }
    }
    return out;
  };
  return { data: pass(pass(data, true), false), width, height };
}

/** Otsu's threshold: the grey level that best splits the picture into two classes. */
export function otsu(data: Uint8Array): number {
  const histogram = new Array<number>(256).fill(0);
  for (const value of data) histogram[value] = (histogram[value] ?? 0) + 1;
  let total = 0;
  for (let level = 0; level < 256; level++) total += level * (histogram[level] ?? 0);
  let below = 0;
  let belowSum = 0;
  let best = 0;
  let threshold = 127;
  for (let level = 0; level < 256; level++) {
    below += histogram[level] ?? 0;
    if (below === 0) continue;
    const above = data.length - below;
    if (above === 0) break;
    belowSum += level * (histogram[level] ?? 0);
    const meanBelow = belowSum / below;
    const meanAbove = (total - belowSum) / above;
    const between = below * above * (meanBelow - meanAbove) ** 2;
    if (between > best) {
      best = between;
      threshold = level;
    }
  }
  return threshold;
}

/** The pixel indexes of the largest 4-connected area above the threshold. */
function largestBright({ data, width, height }: Grey, threshold: number): number[] {
  const seen = new Uint8Array(data.length);
  const stack: number[] = [];
  let largest: number[] = [];
  for (let start = 0; start < data.length; start++) {
    if (seen[start] || (data[start] ?? 0) <= threshold) continue;
    const area: number[] = [];
    seen[start] = 1;
    stack.push(start);
    while (stack.length) {
      const i = stack.pop() ?? 0;
      area.push(i);
      const x = i % width;
      const neighbours = [
        x > 0 ? i - 1 : -1,
        x < width - 1 ? i + 1 : -1,
        i >= width ? i - width : -1,
        i < width * (height - 1) ? i + width : -1,
      ];
      for (const n of neighbours) {
        if (n >= 0 && !seen[n] && (data[n] ?? 0) > threshold) {
          seen[n] = 1;
          stack.push(n);
        }
      }
    }
    if (area.length > largest.length) largest = area;
  }
  return largest;
}

/** The area of a quad (shoelace), positive for any winding. */
export function quadArea(quad: Quad): number {
  let twice = 0;
  for (let i = 0; i < 4; i++) {
    const a = quad[i] as Point;
    const b = quad[(i + 1) % 4] as Point;
    twice += a.x * b.y - b.x * a.y;
  }
  return Math.abs(twice) / 2;
}

/**
 * The corners of the paper in a grey picture (a small copy, a few hundred pixels across), or null when no single
 * bright area looks like a sheet: too small, the whole picture, or far from four-sided.
 */
export function findCorners(grey: Grey): Quad | null {
  const { width, height } = grey;
  const smooth = blur(grey, Math.max(1, Math.round(Math.min(width, height) / 100)));
  const area = largestBright(smooth, otsu(smooth.data));
  const size = width * height;
  if (area.length < size * 0.08 || area.length > size * 0.97) return null;

  let topLeft = { x: 0, y: 0, score: Infinity };
  let bottomRight = { x: 0, y: 0, score: -Infinity };
  let topRight = { x: 0, y: 0, score: -Infinity };
  let bottomLeft = { x: 0, y: 0, score: Infinity };
  for (const i of area) {
    const x = i % width;
    const y = (i - x) / width;
    if (x + y < topLeft.score) topLeft = { x, y, score: x + y };
    if (x + y > bottomRight.score) bottomRight = { x, y, score: x + y };
    if (x - y > topRight.score) topRight = { x, y, score: x - y };
    if (x - y < bottomLeft.score) bottomLeft = { x, y, score: x - y };
  }
  const quad: Quad = [
    { x: topLeft.x, y: topLeft.y },
    { x: topRight.x + 1, y: topRight.y },
    { x: bottomRight.x + 1, y: bottomRight.y + 1 },
    { x: bottomLeft.x, y: bottomLeft.y + 1 },
  ];
  // A sheet fills most of its own corners; a blob or two joined areas do not.
  const filled = area.length / Math.max(1, quadArea(quad));
  return filled > 0.85 && filled < 1.15 ? quad : null;
}

/** Corners found on a small copy, in the pixels of the full picture. */
export function scaleQuad(quad: Quad, factor: number): Quad {
  return quad.map((p) => ({ x: p.x * factor, y: p.y * factor })) as Quad;
}

/** The corners of the whole picture, for when no sheet was found. */
export function wholePicture(width: number, height: number): Quad {
  return [
    { x: 0, y: 0 },
    { x: width, y: 0 },
    { x: width, y: height },
    { x: 0, y: height },
  ];
}

const distance = (a: Point, b: Point) => Math.hypot(a.x - b.x, a.y - b.y);

/** The size of the straightened picture: the longer of each pair of opposite sides, at most `longest` across. */
export function straightSize(quad: Quad, longest = 2400): { width: number; height: number } {
  const [tl, tr, br, bl] = quad;
  const width = Math.max(distance(tl, tr), distance(bl, br));
  const height = Math.max(distance(tl, bl), distance(tr, br));
  const factor = Math.min(1, longest / Math.max(width, height));
  return {
    width: Math.max(1, Math.round(width * factor)),
    height: Math.max(1, Math.round(height * factor)),
  };
}

/** Solves a·x = b by Gaussian elimination with partial pivoting; null when singular. */
function solve(a: number[][], b: number[]): number[] | null {
  const n = b.length;
  const m = a.map((row, i) => [...row, b[i] ?? 0]);
  for (let col = 0; col < n; col++) {
    let pivot = col;
    for (let r = col + 1; r < n; r++) {
      if (Math.abs(m[r]?.[col] ?? 0) > Math.abs(m[pivot]?.[col] ?? 0)) pivot = r;
    }
    const top = m[pivot] as number[];
    if (Math.abs(top[col] ?? 0) < 1e-12) return null;
    [m[col], m[pivot]] = [top, m[col] as number[]];
    const row = m[col] as number[];
    for (let r = 0; r < n; r++) {
      if (r === col) continue;
      const other = m[r] as number[];
      const factor = (other[col] ?? 0) / (row[col] ?? 1);
      for (let c = col; c <= n; c++) other[c] = (other[c] ?? 0) - factor * (row[c] ?? 0);
    }
  }
  return m.map((row, i) => (row[n] ?? 0) / (row[i] ?? 1));
}

/** The 3×3 homography (row by row, last entry 1) that takes each `from` corner to the matching `to` corner. */
export function homography(from: Quad, to: Quad): number[] | null {
  const a: number[][] = [];
  const b: number[] = [];
  for (let i = 0; i < 4; i++) {
    const { x, y } = from[i] as Point;
    const { x: u, y: v } = to[i] as Point;
    a.push([x, y, 1, 0, 0, 0, -u * x, -u * y]);
    b.push(u);
    a.push([0, 0, 0, x, y, 1, -v * x, -v * y]);
    b.push(v);
  }
  const h = solve(a, b);
  return h ? [...h, 1] : null;
}

/** A point through a homography. */
export function project(h: number[], { x, y }: Point): Point {
  const w = (h[6] ?? 0) * x + (h[7] ?? 0) * y + (h[8] ?? 1);
  return {
    x: ((h[0] ?? 0) * x + (h[1] ?? 0) * y + (h[2] ?? 0)) / w,
    y: ((h[3] ?? 0) * x + (h[4] ?? 0) * y + (h[5] ?? 0)) / w,
  };
}

/**
 * The part of an RGBA picture inside the corners, straightened to `width`×`height`: every output pixel is sampled
 * (bilinear) at the point the homography from the rectangle back to the corners gives.
 */
export function straighten(
  rgba: Uint8ClampedArray,
  sourceWidth: number,
  sourceHeight: number,
  quad: Quad,
  width: number,
  height: number,
): Uint8ClampedArray<ArrayBuffer> {
  const out = new Uint8ClampedArray(width * height * 4);
  const back = homography(wholePicture(width, height), quad);
  if (!back) return out;
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const p = project(back, { x: x + 0.5, y: y + 0.5 });
      const sx = Math.min(sourceWidth - 1, Math.max(0, p.x - 0.5));
      const sy = Math.min(sourceHeight - 1, Math.max(0, p.y - 0.5));
      const x0 = Math.floor(sx);
      const y0 = Math.floor(sy);
      const x1 = Math.min(sourceWidth - 1, x0 + 1);
      const y1 = Math.min(sourceHeight - 1, y0 + 1);
      const fx = sx - x0;
      const fy = sy - y0;
      const o = (y * width + x) * 4;
      for (let c = 0; c < 4; c++) {
        const at = (px: number, py: number) => rgba[(py * sourceWidth + px) * 4 + c] ?? 0;
        const top = at(x0, y0) * (1 - fx) + at(x1, y0) * fx;
        const bottom = at(x0, y1) * (1 - fx) + at(x1, y1) * fx;
        out[o + c] = top * (1 - fy) + bottom * fy;
      }
    }
  }
  return out;
}

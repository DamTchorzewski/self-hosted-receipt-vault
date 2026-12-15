import { describe, expect, it } from "vitest";
import {
  findCorners,
  homography,
  otsu,
  project,
  straighten,
  straightSize,
  type Grey,
  type Point,
  type Quad,
} from "./edges";

/** Is the point inside the convex quad (clockwise on screen)? */
function inside(quad: Quad, p: Point): boolean {
  for (let i = 0; i < 4; i++) {
    const a = quad[i] as Point;
    const b = quad[(i + 1) % 4] as Point;
    if ((b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x) < 0) return false;
  }
  return true;
}

/** A dark, slightly noisy table with a light sheet on it. */
function photo(width: number, height: number, sheet: Quad | null): Grey {
  const data = new Uint8Array(width * height);
  let seed = 7;
  const noise = () => {
    seed = (seed * 1103515245 + 12345) % 2 ** 31;
    return (seed % 21) - 10;
  };
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const paper = sheet !== null && inside(sheet, { x: x + 0.5, y: y + 0.5 });
      data[y * width + x] = (paper ? 225 : 70) + noise();
    }
  }
  return { data, width, height };
}

const near = (found: Quad | null, expected: Quad, tolerance: number) => {
  expect(found).not.toBeNull();
  found?.forEach((p, i) => {
    expect(Math.abs(p.x - (expected[i] as Point).x)).toBeLessThanOrEqual(tolerance);
    expect(Math.abs(p.y - (expected[i] as Point).y)).toBeLessThanOrEqual(tolerance);
  });
};

describe("findCorners", () => {
  it("finds a receipt lying askew on a table", () => {
    const sheet: Quad = [
      { x: 110, y: 40 },
      { x: 250, y: 70 },
      { x: 205, y: 360 },
      { x: 60, y: 330 },
    ];
    near(findCorners(photo(320, 400, sheet)), sheet, 6);
  });

  it("finds a sheet seen in perspective", () => {
    const sheet: Quad = [
      { x: 90, y: 50 },
      { x: 230, y: 50 },
      { x: 290, y: 370 },
      { x: 30, y: 370 },
    ];
    near(findCorners(photo(320, 400, sheet)), sheet, 6);
  });

  it("finds nothing on an empty table or when the paper fills the picture", () => {
    expect(findCorners(photo(200, 200, null))).toBeNull();
    const all: Quad = [
      { x: -5, y: -5 },
      { x: 205, y: -5 },
      { x: 205, y: 205 },
      { x: -5, y: 205 },
    ];
    expect(findCorners(photo(200, 200, all))).toBeNull();
  });
});

describe("otsu", () => {
  it("splits two grey levels between them", () => {
    const data = new Uint8Array([...new Array(50).fill(60), ...new Array(50).fill(200)]);
    const t = otsu(data);
    expect(t).toBeGreaterThanOrEqual(60);
    expect(t).toBeLessThan(200);
  });
});

describe("homography", () => {
  it("takes each corner to its rectangle corner and keeps lines straight", () => {
    const from: Quad = [
      { x: 12, y: 30 },
      { x: 300, y: 10 },
      { x: 280, y: 410 },
      { x: 40, y: 380 },
    ];
    const to: Quad = [
      { x: 0, y: 0 },
      { x: 100, y: 0 },
      { x: 100, y: 150 },
      { x: 0, y: 150 },
    ];
    const h = homography(from, to);
    expect(h).not.toBeNull();
    from.forEach((p, i) => {
      const q = project(h ?? [], p);
      expect(q.x).toBeCloseTo((to[i] as Point).x, 6);
      expect(q.y).toBeCloseTo((to[i] as Point).y, 6);
    });
  });
});

describe("straighten", () => {
  it("cuts the inside of the corners out at the size of its longer sides", () => {
    const width = 8;
    const height = 6;
    const rgba = new Uint8ClampedArray(width * height * 4);
    for (let y = 0; y < height; y++) {
      for (let x = 0; x < width; x++) {
        const o = (y * width + x) * 4;
        rgba.set([x * 30, y * 40, 0, 255], o);
      }
    }
    const quad: Quad = [
      { x: 2, y: 1 },
      { x: 6, y: 1 },
      { x: 6, y: 5 },
      { x: 2, y: 5 },
    ];
    const size = straightSize(quad);
    expect(size).toEqual({ width: 4, height: 4 });
    const out = straighten(rgba, width, height, quad, size.width, size.height);
    expect(Array.from(out.slice(0, 4))).toEqual([60, 40, 0, 255]);
    expect(Array.from(out.slice(-4))).toEqual([150, 160, 0, 255]);
  });

  it("caps the longest side", () => {
    const quad: Quad = [
      { x: 0, y: 0 },
      { x: 3000, y: 0 },
      { x: 3000, y: 4000 },
      { x: 0, y: 4000 },
    ];
    expect(straightSize(quad, 2000)).toEqual({ width: 1500, height: 2000 });
  });
});

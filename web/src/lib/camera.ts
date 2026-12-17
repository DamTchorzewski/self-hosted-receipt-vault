/**
 * The live camera of the phone's scan page: the back camera as a video stream, its torch when the device has one,
 * and a picture taken from the stream. Where the browser has no camera access (or it is refused) the page falls back
 * to the system camera through a file input.
 */
export interface Camera {
  stream: MediaStream;
  track: MediaStreamTrack;
  /** The device can switch its torch on (Chrome on Android; not Safari). */
  torch: boolean;
}

/** Opens the back camera, or null when there is none, the browser cannot, or the person said no. */
export async function openCamera(): Promise<Camera | null> {
  if (!navigator.mediaDevices?.getUserMedia) return null;
  try {
    const stream = await navigator.mediaDevices.getUserMedia({
      audio: false,
      video: {
        facingMode: { ideal: "environment" },
        width: { ideal: 1920 },
        height: { ideal: 1080 },
      },
    });
    const track = stream.getVideoTracks()[0];
    if (!track) {
      closeCamera({ stream });
      return null;
    }
    const capabilities = (track.getCapabilities?.() ?? {}) as { torch?: boolean };
    return { stream, track, torch: capabilities.torch === true };
  } catch {
    return null;
  }
}

/** Switches the torch; false when the device refused. */
export async function setTorch(track: MediaStreamTrack, on: boolean): Promise<boolean> {
  try {
    await track.applyConstraints({ advanced: [{ torch: on } as MediaTrackConstraintSet] });
    return true;
  } catch {
    return false;
  }
}

export function closeCamera(camera: Pick<Camera, "stream">): void {
  for (const track of camera.stream.getTracks()) track.stop();
}

/** The current frame of the video as a JPEG file, or null before the video shows anything. */
export async function takePicture(video: HTMLVideoElement, now = new Date()): Promise<File | null> {
  const { videoWidth: width, videoHeight: height } = video;
  if (!width || !height) return null;
  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  canvas.getContext("2d")?.drawImage(video, 0, 0, width, height);
  const blob = await new Promise<Blob | null>((resolve) =>
    canvas.toBlob(resolve, "image/jpeg", 0.92),
  );
  if (!blob) return null;
  const stamp = now.toISOString().slice(0, 19).replace(/[-:]/g, "").replace("T", "-");
  return new File([blob], `receipt-${stamp}.jpg`, {
    type: "image/jpeg",
    lastModified: now.getTime(),
  });
}

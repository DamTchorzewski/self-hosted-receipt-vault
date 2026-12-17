import { afterEach, describe, expect, it, vi } from "vitest";
import { openCamera, setTorch } from "./camera";

function fakeTrack(capabilities: object, apply = vi.fn().mockResolvedValue(undefined)) {
  return { getCapabilities: () => capabilities, applyConstraints: apply, stop: vi.fn() };
}

function withCamera(getUserMedia: unknown) {
  Object.defineProperty(navigator, "mediaDevices", {
    configurable: true,
    value: getUserMedia ? { getUserMedia } : undefined,
  });
}

afterEach(() => withCamera(undefined));

describe("openCamera", () => {
  it("is null where the browser has no camera access", async () => {
    withCamera(undefined);
    expect(await openCamera()).toBeNull();
  });

  it("is null when the person refuses", async () => {
    withCamera(vi.fn().mockRejectedValue(new DOMException("no", "NotAllowedError")));
    expect(await openCamera()).toBeNull();
  });

  it("asks for the back camera and finds the torch", async () => {
    const track = fakeTrack({ torch: true });
    const getUserMedia = vi.fn().mockResolvedValue({
      getVideoTracks: () => [track],
      getTracks: () => [track],
    });
    withCamera(getUserMedia);
    const camera = await openCamera();
    expect(camera?.torch).toBe(true);
    expect(getUserMedia.mock.calls[0]?.[0].video.facingMode).toEqual({ ideal: "environment" });
  });

  it("has no torch when the device does not say so", async () => {
    const track = fakeTrack({});
    withCamera(
      vi.fn().mockResolvedValue({ getVideoTracks: () => [track], getTracks: () => [track] }),
    );
    expect((await openCamera())?.torch).toBe(false);
  });
});

describe("setTorch", () => {
  it("says whether the device switched it", async () => {
    const ok = fakeTrack({ torch: true });
    expect(await setTorch(ok as unknown as MediaStreamTrack, true)).toBe(true);
    expect(ok.applyConstraints).toHaveBeenCalledWith({ advanced: [{ torch: true }] });
    const refused = fakeTrack({}, vi.fn().mockRejectedValue(new Error("no")));
    expect(await setTorch(refused as unknown as MediaStreamTrack, true)).toBe(false);
  });
});

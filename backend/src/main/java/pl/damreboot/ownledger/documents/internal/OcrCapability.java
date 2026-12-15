package pl.damreboot.ownledger.documents.internal;

import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.system.api.Capability;
import pl.damreboot.ownledger.system.api.CapabilityStatus;
import pl.damreboot.ownledger.system.api.CapabilityStatus.State;

/** Whether photos and scans are read (Tesseract installed and switched on). */
@Component
class OcrCapability implements Capability {

    private final Ocr ocr;
    private final ReadingProperties reading;

    OcrCapability(Ocr ocr, ReadingProperties reading) {
        this.ocr = ocr;
        this.reading = reading;
    }

    @Override
    public CapabilityStatus status() {
        if (!reading.ocr()) {
            return new CapabilityStatus(
                    "ocr", "OCR", State.OFF, "OCR is switched off: photos and scans are kept without their text.");
        }
        return ocr.available()
                ? new CapabilityStatus("ocr", "OCR", State.ON, "Photos and scans are read with Tesseract.")
                : new CapabilityStatus(
                        "ocr",
                        "OCR",
                        State.PROBLEM,
                        "Tesseract is not installed on the server: photos and scans are kept without their text.");
    }
}

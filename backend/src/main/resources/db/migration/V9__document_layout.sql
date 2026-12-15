-- Where the lines of a document's first page are (OCR boxes or the PDF text layer), to mark them on the scan.
-- Documents read before this version get it when they are read again.
ALTER TABLE document ADD COLUMN layout TEXT;

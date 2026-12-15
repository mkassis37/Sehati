# Sehati scanner and on-device AI/OCR evaluation

Updated: 2026-12-15
Branch: `quality/bilingual-redesign`

## Product direction

Keep one medical scanner with two connected paths:

1. Capture, crop, enhance, reorder and export multi-page documents as a clean PDF.
2. Read scanned lab reports locally, propose candidate results in Arabic and English, and require a person to review every candidate before it is saved.

The original PDF remains the source of truth and is saved through `SecureMedicalDocumentStore`. OCR output is provisional; it must never overwrite source pages or automatically create a medical record.

## Current Sehati baseline (verified in source)

- CameraX 1.5.3 for camera preview and capture.
- OpenCV 4.14.0 for document edge detection, perspective correction and image filters.
- PDF export with Android `PdfDocument`.
- PDFBox Android 2.0.27.0 for positioned text extraction from digital PDFs.
- Tesseract4Android 4.9.0 with the bundled Arabic traineddata for local Arabic OCR and hOCR word boxes.
- Google ML Kit Text Recognition 16.0.1 for local Latin/English OCR and positioned text elements.
- A conservative table parser that returns review candidates; the user confirms each value before writing a `LabResult`.
- Existing file storage encrypts medical documents with Android Keystore AES-GCM and keeps attachments associated with a family member.

## Implementation in this phase

- The scanner's returned PDF can now be launched directly from the Lab Results screen.
- On successful scan, the generated PDF is passed to the existing local `LabPdfReader` pipeline without asking the user to pick the same file again.
- The existing bilingual OCR pipeline reads it locally and offers candidates for review.
- Existing explicit save actions continue to store encrypted copies; the temporary scanner PDF is deleted when the Lab Results reader leaves composition.
- Scanner PDF handoff validates the generated filename, canonical parent directory, file existence and 25 MB size limit.
- The Lab Results page preview no longer manually recycles a bitmap while Compose may still be drawing it.
- Unit tests cover valid scanner output, invalid prefixes, traversal-like names, missing files, and oversized PDFs.

## External free/open options reviewed

### 1. Keep the current local stack as the production baseline

Tesseract is open source under Apache 2.0 and provides Arabic trained data. ML Kit Text Recognition v2 provides a maintained on-device text recognizer for Latin and several other scripts, but its supported script list does not include Arabic. This matches Sehati's current split: Tesseract for Arabic and ML Kit for Latin/English.

References:
- Tesseract: https://tesseract-ocr.github.io/tessdoc/
- ML Kit Text Recognition v2: https://developers.google.com/ml-kit/vision/text-recognition/v2

### 2. PaddleOCR Arabic PP-OCRv5 — prototype candidate, not yet production-approved

PaddleOCR publishes an Arabic PP-OCRv5 mobile recognition model and lists Arabic, Persian, Uyghur, Urdu, Pashto, Kurdish, Sindhi, Balochi and English. Its model catalogue reports 81.27 for its own recognition benchmark and about 7.6 MB for the recognizer. Those vendor benchmark figures are not a claim about accuracy on Sehati's clinical reports.

The official Android deployment guide documents an ONNX-based Android SDK and mobile model assets. Before adding the Arabic recognizer, we still need to prove:
- the exact Arabic model artifact can be exported/loaded in the Android SDK's ONNX path;
- detection and recognition models use compatible input/output tensors and dictionary decoding;
- Arabic/Latin mixed lines and lab-table columns stay correctly associated;
- Android native libraries coexist with Sehati's existing OpenCV 4.14.0 and pass API 36 and 16 KB tests;
- model size, cold-start latency, peak memory and battery cost are acceptable.

Decision: benchmark PaddleOCR in an isolated prototype before adding it to the app dependency graph. Do not downgrade OpenCV or replace the current OCR engines without a measured win on the same synthetic, non-identifying corpus.

References:
- Android deployment: https://www.paddleocr.ai/latest/en/version3.x/inference_deployment/cross_platform/android_deployment.html
- PP-OCRv5 multilingual models: https://www.paddleocr.ai/main/en/version3.x/algorithm/PP-OCRv5/PP-OCRv5_multi_languages.html
- Text recognition models: https://www.paddleocr.ai/latest/en/version3.x/module_usage/text_recognition.html
- Android SDK source: https://github.com/PaddlePaddle/PaddleOCR/tree/main/deploy/ppocr-android

### 3. Google ML Kit Document Scanner API — optional scanner comparison only

Google's Android Document Scanner API provides automatic capture, edge detection, rotation, crop and image cleanup. Google documents the flow as on-device and says its UI/models are dynamically delivered by Google Play services, adding about 300 KB to the app binary. The first use may wait for those modules to download, and the API requires at least 1.7 GB device RAM.

Decision: do not replace the custom CameraX scanner in this offline-first app now. It is a possible fallback/comparison for devices with Google Play services, but the current scanner is already integrated with PDF handoff, tests and the local workflow.

Reference:
- https://developers.google.com/ml-kit/vision/doc-scanner/android

## Safety and release gates

- No reports, OCR text or patient identifiers are sent to external AI services.
- No OCR candidate is automatically saved or used to provide a diagnosis.
- Preserve raw test label, displayed result, unit, reference range and source PDF. Never guess missing units or reference intervals.
- Ambiguous rows remain unselected for human review.
- Never use real patient files for public benchmarks or commit them to GitHub.
- Run unit tests, lint, API 36 instrumentation, API 36 16 KB instrumentation and native library alignment checks after every scanner/OCR change.
- Measure APK/AAB size and memory impact before adding any additional model/runtime.
- Do not change Room schema, SQLCipher, Android Keystore, backup compatibility, applicationId, signing, or release configuration as part of OCR experiments.

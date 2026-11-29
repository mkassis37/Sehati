# Sehati OCR engine evaluation and medical-result extraction

Status: evaluation branch only — no production engine is replaced by this document.
Base: Android API 36 candidate, branch `experiment/lab-ocr-engine-evaluation`.
Privacy: all benchmark inputs must be synthetic or public non-identifying samples. Never commit patient PDFs, OCR output containing patient identifiers, or health data.

## Decision summary

Do not add PaddleOCR's Android SDK to the production app yet.

Why:
- The official Android SDK is a real on-device ONNX Runtime pipeline with text boxes, confidence scores, timings, and a separable SDK module. It accepts explicit asset paths for the detection ONNX, recognition ONNX, and recognition dictionary/config.
- Important new finding (checked 2026-11-29): PaddleOCR now publishes `arabic_PP-OCRv5_mobile_rec`, with Arabic, Persian, Uyghur, Urdu, Pashto, Kurdish, Sindhi, Balochi, and English listed as supported scripts/languages. The model catalog reports 81.27 average recognition accuracy and 7.6 MB size for this recognizer. This supersedes the older PP-OCRv3-only Arabic assessment.
- The current Android deployment guide lists PP-OCRv5_mobile alongside the PP-OCRv6 ONNX mobile models, but does not explicitly state that the Arabic PP-OCRv5 recognition artifact is distributed as a ready-to-use ONNX pair. The Arabic recognizer has an official YAML training/config file and dictionary; we must verify/export the inference artifact to ONNX and confirm its input shape, normalization, CTC output, and dictionary exactly match the Android SDK before integration.
- PP-StructureV3 lists Arabic in its general language appendix, but its version-to-language mapping lists Arabic under PP-OCRv3, not PP-OCRv5. Do not infer that the full PP-StructureV3 Arabic table pipeline uses the newer Arabic PP-OCRv5 recognizer without an explicit compatible pipeline test.
- The SDK example uses ONNX Runtime 1.21.1 and OpenCV 4.5.3, while Sehati already uses OpenCV 4.14.0. Adding the demo dependency as-is risks duplicate/native ABI conflicts and an unnecessary downgrade. Any integration must first prove compatibility without changing the existing OpenCV, SQLCipher, camera, or signing setup.

Therefore PaddleOCR is now the leading on-device Arabic OCR prototype candidate, but still not a production-ready drop-in replacement. Keep the existing Tesseract Arabic + ML Kit Latin pipeline as the baseline until the Arabic PP-OCRv5 ONNX pair, detection model, table/layout strategy, and same-device corpus all pass.

## Candidate comparison

| Candidate | Strength | Important limitation | Decision |
|---|---|---|---|
| PDFBox Android (already used) | Extracts positioned text from text-based PDFs; preserves source coordinates | Cannot OCR scanned pages; PDF reading order can be irregular | Keep for digital PDFs |
| Tesseract 4 Android + Arabic traineddata (already used) | Offline Arabic OCR; hOCR word boxes can preserve geometry | Recognition quality varies with scan quality/fonts; does not understand lab table semantics | Keep as Arabic baseline |
| Google ML Kit Text Recognition Latin (already used) | On-device Latin/number recognition with element boxes | Latin script recognizer is not an Arabic recognizer | Keep for Latin/digits baseline |
| PaddleOCR Android SDK + Arabic PP-OCRv5 mobile recognizer | Official Android ONNX SDK; Arabic PP-OCRv5 recognizer is listed at 81.27 average model accuracy and 7.6 MB | Must prove Arabic model export/ONNX compatibility, detector pairing, and dictionary consistency; OpenCV native version conflict must be resolved in the spike | First on-device prototype candidate |
| PP-StructureV3 / Docling TableFormer | Layout detection and table row/column/cell structure; Docling can combine OCR backends (Tesseract, EasyOCR, RapidOCR, Surya) with table structure extraction | Python/document pipeline rather than a ready Android runtime; Arabic tables need corpus-specific validation | Offline benchmark/reference, not Android dependency |
| Surya OCR | OCR, layout analysis, reading order and table recognition across many languages; current repo publishes Arabic benchmark results | Large model/runtime profile and not a ready Android SDK; its repository benchmark is not clinical-report accuracy | Desktop/server comparator only |
| Tabula Java / Camelot | PDF-only table extraction; lattice for ruled lines, stream for whitespace-separated cells; Camelot adds network/hybrid/ML strategies | Text-based PDF only for the core parsers; not an OCR engine and needs separate Android compatibility work | Offline PDF layout comparator, not production dependency |
| OpenAI Platform Responses API | Can pass PDFs with both text extraction and rendered page images; Structured Outputs can constrain responses to a strict JSON schema | Cloud API, needs internet and server-side key handling; medical reports leave the device and default API data controls include abuse-monitoring retention | Optional user-consented cloud comparison only; not default/offline path |

## Root-cause analysis of current 15 failing tests (2026-11-29)

The #495 CI XML report shows 15 assertion failures, all in LabReportParserTest. They are candidate-count mismatches (for example expected 3 but received 7, expected 2 but received 4, and expected 3 but received 9), while debug compilation and Android lint passed. This is not evidence of 15 independent OCR-model recognition faults.

Source inspection found that the parser first tries a header-aware or conservative delimited/vertical-table path, then independently runs several inline regex parsers over all lines, and finally runs a separate tab-delimited parser. The fallback loops were not mutually exclusive and did not skip lines already consumed by a table parser. One physical row could therefore be interpreted again by another fallback with a slightly different inferred test name/unit/reference, creating extra candidates.

A correction was committed to PR #12 at `db4afdcff598f7c4c6c6af3dd423ec284e35e957`: fallback parsing is now exclusive per source line, ordered from specific patterns (prefix flags, microscopy ranges, comparator rows) to general rows, and it skips lines already consumed by the structured parser. The next CI run must verify this hypothesis; no test has been deleted or weakened. If any failures remain, inspect the new XML values and fix the distinct parser rule rather than loosening expected counts.

## Cloud document-AI comparators (benchmark only; not the default app path)

| Service | Documented strengths relevant to lab PDFs | Limitations / safety decision |
|---|---|---|
| Microsoft Azure AI Document Intelligence | Read OCR and Layout list Arabic support; Layout returns document text and table structure | Cloud processing; useful as an external quality reference only, not the offline-first default |
| Google Cloud Document AI | Form Parser extracts OCR text, key-value pairs, tables, and checkboxes; documented for 200+ languages | Cloud processing; Google notes that key-value quality can be lower for some languages, so Arabic medical rows need independent measurement |
| Amazon Textract | Supports tables/forms and lists Arabic within one of its language support categories | Language support differs by operation/category; verify the exact API operation before using it. Cloud processing only |
| OpenAI Platform Responses API | PDF input processing can include extracted PDF text plus rendered page images; Structured Outputs can constrain an answer to a strict JSON schema | Schema-valid JSON is not proof that the medical data is correct. API data leaves the device; default data controls list 30-day abuse-monitoring retention for Responses/Chat Completions, with ZDR subject to eligibility/configuration. Never put an API key in an Android client. Optional user-consented comparison only |

No cloud engine is enabled by this project or receives medical reports. Any future opt-in cloud experiment must be server-mediated, use a secret manager for credentials, disclose the transfer, allow cancellation, minimize/redact data, and be gated by the user's explicit action and the applicable data-retention/compliance configuration.

## Target architecture

1. **Source intake** — preserve original PDF/image URI and page count; enforce current size/page limits.
2. **Digital PDF path** — PDFBox text + character coordinates. Avoid OCR when a reliable text layer exists, but retain page rendering for visual verification.
3. **Scanned/image path** — pluggable on-device OCR providers. Baseline: Tesseract Arabic + ML Kit Latin. Experimental providers must return tokens/lines with bounding boxes and confidence, not a flattened text blob.
4. **Layout normalization** — group tokens into rows by vertical overlap, preserve left/right coordinates, detect column boundaries, distinguish RTL/LTR segments per row. Do not assume that a whole page has one reading direction.
5. **Table interpretation** — use detected headers and column geometry to identify analyte, result, unit, reference interval, flag, specimen, and comments. Reject ambiguous rows instead of guessing.
6. **Medical normalization** — retain the original label and unit; attach LOINC only when an exact, defensible mapping is known; validate units against UCUM only when a valid code exists. Never infer a clinical code from a vague name.
7. **Human review** — show original page, bounding-box highlight, raw OCR text, parsed candidate, confidence, and uncertainty. Require explicit user confirmation before writing a LabResult.
8. **Persistence** — preserve the original encrypted report and family-member ownership. No OCR provider may upload data or call a remote API.

## Medical terminology rules

- LOINC identifies observations/tests; it does not determine the patient's result or reference interval.
- UCUM represents units; preserve the laboratory's displayed unit string even when a UCUM mapping is unavailable.
- HL7 FHIR Observation is a useful interoperability model for code, value, unit, reference range, interpretation, specimen, and effective time. It is not a reason to force an uncertain parse into a structured record.
- Existing Room LabResult schema must not be changed until a separately reviewed migration is designed and tested. Do not backfill guessed codes.

## Benchmark corpus

Use public sample layouts only after checking their redistribution/license terms. Where the PDF itself cannot be redistributed, record its URL and create synthetic, de-identified fixtures that reproduce only the column layout.

Required strata:
- Digital PDF with embedded text and positioned columns.
- Scanned PDF at 150, 200, and 300 DPI.
- English CBC and chemistry reports.
- Arabic or bilingual urine/CBC/chemistry reports.
- Separate NORMAL and ABNORMAL result columns.
- Split LOW/HIGH reference columns.
- Borderless whitespace-aligned tables and boxed tables.
- Multi-column pages, repeated headers, page breaks, footnotes, stamps, and Arabic comments.
- Arabic-Indic and Western digits; decimal dot/comma; signs <, <=, >, >=; qualitative results (Nil, Trace, Hazy, Positive, Negative); units such as mg/dL, mmol/L, ng/mL, g/dL, /HPF.

For every fixture keep expected values as synthetic test data: analyte, raw result, numeric/qualitative value, unit, low/high range, flag, source page, and expected ambiguity/review state.

## Metrics and release gates

Report each engine separately; do not combine metrics into one vague accuracy score.

- Character Error Rate (CER) separately for Arabic, Latin, and digits.
- Word Error Rate (WER) separately for Arabic and English.
- Table cell exact-match accuracy for analyte/result/unit/range/flag.
- Row association accuracy: whether every result remains attached to its correct analyte.
- False-accept rate: ambiguous or incorrect rows incorrectly presented as safe candidates.
- Confidence calibration: compare confidence with observed correctness.
- Cold model load, per-page latency, peak memory, APK/AAB size delta, battery/thermal behavior.
- Offline proof: block network during OCR and confirm successful local processing.
- Device matrix: API 26 baseline, API 36, and 16 KB page-size environment; inspect native ELF PT_LOAD alignment for all bundled .so files.

Hard safety gates:
- No wrong analyte/result/unit/range association in the accepted validation corpus.
- Ambiguous rows are withheld for review, never auto-saved.
- Original report remains attached to the correct family member.
- No network transmission of report bytes or OCR text.
- No regression to camera, scanner, SQLCipher, backup/restore, signing, or existing data.
- All unit tests, lint, debug build, instrumentation, and native compatibility checks pass.

## Execution sequence

### Phase A — baseline and failing tests
1. Capture the exact failing Gradle test names/assertions and test XML for the current API 36 candidate.
2. Fix parser logic from the failing examples; never weaken assertions merely to get green CI.
3. Add regression fixtures for each fixed case.
4. Keep PR #12 open and unmerged until its complete existing CI is green.

### Phase B — independent engine prototype
1. Download candidate model assets only from official release/model links and record exact version, SHA-256, license, and size.
2. Acquire official `arabic_PP-OCRv5_mobile_rec` and its dictionary/config; verify license, exact archive SHA-256, actual compressed/uncompressed sizes, and whether the published inference artifact is ONNX or Paddle-native.
3. If needed, export/convert the Arabic recognizer to ONNX using the official Paddle export/conversion path. Compare tensor input dimensions, normalization, output shape, CTC decoding, and dictionary ordering against the Android SDK. Pair it with a detector that can reliably locate Arabic/Latin lab lines.
4. Prototype the SDK in this separate branch/module, not in the main app dependency graph.
5. If dependency conflicts arise with OpenCV 4.14.0 or native libraries, stop and resolve in the prototype; do not downgrade production OpenCV.
6. Run identical synthetic/public page fixtures through baseline and candidate on the same device.

### Phase C — layout/table evaluation
1. Compare PP-StructureV3 output against PDFBox coordinates and the current hOCR/ML Kit geometry.
2. Determine whether table structure recognition can handle bilingual Arabic/English lab tables. If not, use OCR boxes plus explicit column/header inference; do not claim table AI support.
3. Preserve raw source text and boxes for every candidate.

### Phase D — standards and review UX
1. Add optional terminology metadata only after exact LOINC/UCUM mapping sources and licensing are reviewed.
2. Keep source label/unit and source snippet even when a standard code is attached.
3. Display page crop/highlight and require confirmation before saving.

### Phase E — rollout
1. Keep new OCR behind an internal feature flag.
2. Compare results without changing existing saved records.
3. Enable only after all gates pass and a migration/rollback plan is reviewed.
4. Produce a signed candidate only after the separate API 36, 16 KB, privacy, and device acceptance gates pass.

## Research references

- PaddleOCR Android deployment: https://www.paddleocr.ai/latest/en/version3.x/inference_deployment/cross_platform/android_deployment.html
- PaddleOCR PP-StructureV3 usage and supported languages: https://github.com/PaddlePaddle/PaddleOCR/blob/main/docs/version3.x/pipeline_usage/PP-StructureV3.en.md
- PaddleOCR PP-StructureV3 introduction: https://www.paddleocr.ai/main/en/version3.x/algorithm/PP-StructureV3/PP-StructureV3.html
- PaddleOCR current text recognition model list (includes arabic_PP-OCRv5_mobile_rec): https://www.paddleocr.ai/latest/en/version3.x/module_usage/text_recognition.html
- PaddleOCR PP-OCRv5 multilingual model list: https://github.com/PaddlePaddle/PaddleOCR/blob/main/docs/version3.x/algorithm/PP-OCRv5/PP-OCRv5_multi_languages.en.md
- PaddleOCR Arabic PP-OCRv5 config: https://github.com/PaddlePaddle/PaddleOCR/blob/main/configs/rec/PP-OCRv5/multi_language/arabic_PP-OCRv5_mobile_rec.yaml
- PaddleOCR Android SDK source: https://github.com/PaddlePaddle/PaddleOCR/tree/main/deploy/ppocr-android
- Docling model catalog and pipeline options: https://docling-project.github.io/docling/usage/model_catalog/ and https://docling-project.github.io/docling/reference/pipeline_options/
- Surya OCR: https://github.com/datalab-to/surya
- Camelot PDF table extraction: https://camelot-py.readthedocs.io/en/stable/
- OpenAI Responses PDF file inputs: https://developers.openai.com/api/docs/guides/file-inputs
- OpenAI Structured Outputs: https://developers.openai.com/api/docs/guides/structured-outputs
- OpenAI API data controls: https://developers.openai.com/api/docs/guides/your-data
- OpenAI API key security: https://developers.openai.com/api/reference/overview
- Tesseract: https://github.com/tesseract-ocr/tesseract
- Tabula Java: https://github.com/tabulapdf/tabula-java
- LOINC: https://loinc.org/
- UCUM: https://ucum.org/
- HL7 FHIR Observation: https://hl7.org/fhir/observation.html

## Current evidence / not yet run

- Source inspection confirms Sehati already uses PDFBox Android, Tesseract4Android with local Arabic traineddata, and ML Kit Latin text recognition.
- Source inspection confirms the current OCR flow is local and returns word/element geometry for the two OCR streams.
- Source inspection confirms the app uses OpenCV 4.14.0; PaddleOCR's official Android SDK sample declares OpenCV 4.5.3 and ONNX Runtime 1.21.1.
- Current public documentation lists arabic_PP-OCRv5_mobile_rec (81.27 average model accuracy; 7.6 MB) and lists Arabic as a supported language. These are vendor model-catalog metrics, not accuracy on Sehati's medical-report corpus.
- The official Android deployment page provides an ONNX SDK and PP-OCRv5 mobile model integration path, but Arabic-specific ONNX pairing/decoding compatibility still needs proof.
- Docling offers pluggable OCR backends and TableFormer table-structure extraction; it is a benchmark reference, not an Android dependency.
- OpenAI Responses can inspect PDF text plus page images and return schema-constrained JSON, but this is a cloud path; do not send medical PDFs by default. Keep it strictly optional and user-consented if ever evaluated.
- No Paddle model has yet been downloaded, converted, run against Sehati reports, or integrated.
- No real-world OCR accuracy claim is made until the benchmark and device runs are completed.

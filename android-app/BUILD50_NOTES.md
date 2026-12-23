# Build 50 scope

Build 50 begins from the verified and installed Build 49 baseline.

## Master library and reusable subject assignments

- My Study Materials remains the central master library and preserves one app-private original per imported item.
- A material can be assigned to more than one subject without making duplicate copies.
- Assigning from the master library adds a subject assignment rather than moving the material out of the master library.
- A material opened from a subject can also be assigned to another subject.
- Removing a material from one subject removes only that assignment. The master-library original and any other subject assignments remain intact.
- Existing single-subject assignments from earlier builds are migrated when the library is read; no original material file is renamed or deleted.
- Extracted text continues to be stored only inside Simple Study. It is not exported to Android Files automatically.

## Deliberate limits

This increment focuses on safe master-library reuse and subject assignment integrity. It does not yet claim to add OCR for scanned/image-only PDFs, automatic chapter detection, or advanced document cleanup. Those remain follow-on material-processing work and must be tested separately.

## Build and signing

The existing Android build workflow and persistent signing configuration are preserved. Build 50 uses the same application ID and signing identity so the APK can update the installed Simple Study app without uninstalling it or intentionally clearing app data.

# ADR-005: Require Private, Authorized Storage for Medical Attachments

- **Status:** Proposed
- **Date:** 2027-01-01
- **Context:** Android models local attachment metadata, but that alone does not establish a complete cloud document storage service.
- **Decision:** Any future server-side medical attachment capability must use private object storage, opaque object identifiers, short-lived authorized retrieval, strict content limits, malware scanning, encryption, access auditing and defined deletion/backup expiry behavior.
- **Consequences:** Public object URLs and authorization based only on possession of an object key are prohibited. Provider access must be checked for every retrieval. File names and contents must not be emitted into ordinary application logs.
- **Implementation gate:** Approve data classification, retention, encryption/key ownership, scanning and deletion design before implementing cloud upload/download.

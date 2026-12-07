# Cloudflare R2 Integration Plan for Otho

Integrate Cloudflare R2 into the Otho project (NestJS backend on Render, Neon PostgreSQL database, and Android app) for scalable, secure object storage of images, documents, and generated AI assets.

## User Review Required

> [!IMPORTANT]
> - **Cloudflare R2 Variables**: Ensure `R2_ACCOUNT_ID`, `R2_ENDPOINT`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, and `R2_BUCKET_NAME` (set to `otho-storage`) are configured in Render environment variables.
> - **Backward Compatibility**: The backend `S3StorageService` will support both Cloudflare R2 variables and legacy S3 variables as fallbacks.

## Proposed Changes

### Backend (NestJS)

#### [MODIFY] [s3.service.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/s3/s3.service.ts)
- Update client initialization to prioritize Cloudflare R2 environment variables (`R2_ACCOUNT_ID`, `R2_ENDPOINT`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET_NAME`, `R2_PUBLIC_URL`) with fallback to AWS S3.
- Configure `forcePathStyle: true` and appropriate region (usually `auto` or `us-east-1` for R2).
- Add `getSignedUrlForObject(objectKey: string, expiresInSeconds: number): Promise<string>` using `@aws-sdk/s3-request-presigner`.
- Add method to check object existence.

#### [NEW] [storage.controller.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/s3/storage.controller.ts)
- Implement dedicated storage REST controller with endpoints:
  - `POST /api/storage/upload`: Upload file with MIME type validation, size limit, and path traversal protection.
  - `GET /api/storage/signed-url/:key`: Generate temporary presigned URLs for secure access.
  - `DELETE /api/storage/:key`: Delete object from R2 storage.
  - `GET /api/storage/health`: Check R2 connection.

#### [MODIFY] [s3.module.ts](file:///C:/Users/Keysonreis/Desktop/Otho/backend/src/s3/s3.module.ts)
- Register `StorageController` in the S3 module.

---

### Android App

#### [MODIFY] [ChatApiClient.kt](file:///C:/Users/Keysonreis/Desktop/Otho/app/src/main/java/com/app/otho/network/ChatApiClient.kt)
- Add API service methods for interacting with storage endpoints (`uploadFile`, `getSignedUrl`, `deleteFile`) if needed.
- Ensure all media (chat attachments, AI generated images, library files) correctly use backend storage URLs and display smoothly with error handling.

## Verification Plan

### Automated Tests
- Build backend (`npm run build`) and Android app (`gradlew assembleDebug`).

### Manual Verification
- Test connection to Cloudflare R2 bucket `otho-storage`.
- Test upload of a test image/document.
- Test generation of signed URL.
- Test deletion of object.
- Verify metadata registration in Neon PostgreSQL.

package com.heroweight.media.storage;

import com.heroweight.media.config.MediaProperties;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.NoSuchUploadException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * The bucket media lives in, and the few things the backend does with it. Files never travel
 * through the API: a phone uploads to addresses signed here, in parts, and plays from an address
 * signed here. The backend itself only reads a file to check it, and writes its poster.
 */
@Component
public class ObjectStore {

    /** One uploaded part of a file that is still being uploaded. */
    public record Part(int number, long size, String etag) {}

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    ObjectStore(S3Client s3, S3Presigner presigner, MediaProperties properties) {
        this.s3 = s3;
        this.presigner = presigner;
        this.bucket = properties.storage().bucket();
    }

    /** Starts an upload in parts and returns the store's id for it. */
    public String startUpload(String key, String contentType) {
        return s3.createMultipartUpload(request -> request.bucket(bucket).key(key).contentType(contentType))
                .uploadId();
    }

    /** An address that one part of an upload can be PUT to, without credentials, for a while. */
    public URI partUrl(String key, String uploadId, int partNumber, Duration validFor) {
        return URI.create(presigner
                .presignUploadPart(presign -> presign.signatureDuration(validFor)
                        .uploadPartRequest(part ->
                                part.bucket(bucket).key(key).uploadId(uploadId).partNumber(partNumber)))
                .url()
                .toString());
    }

    /** The parts of an upload the store has so far, in order. Empty if the upload is gone. */
    public List<Part> parts(String key, String uploadId) {
        try {
            return s3.listPartsPaginator(request -> request.bucket(bucket).key(key).uploadId(uploadId)).parts().stream()
                    .map(part -> new Part(part.partNumber(), part.size(), part.eTag()))
                    .sorted(Comparator.comparingInt(Part::number))
                    .toList();
        } catch (NoSuchUploadException gone) {
            return List.of();
        }
    }

    /** Joins the parts of an upload into the file. */
    public void finishUpload(String key, String uploadId, List<Part> parts) {
        List<CompletedPart> completed = parts.stream()
                .map(part -> CompletedPart.builder()
                        .partNumber(part.number())
                        .eTag(part.etag())
                        .build())
                .toList();
        s3.completeMultipartUpload(request -> request.bucket(bucket)
                .key(key)
                .uploadId(uploadId)
                .multipartUpload(
                        CompletedMultipartUpload.builder().parts(completed).build()));
    }

    /** Gives up an upload and frees its parts. An upload that is gone already is fine. */
    public void abortUpload(String key, String uploadId) {
        try {
            s3.abortMultipartUpload(request -> request.bucket(bucket).key(key).uploadId(uploadId));
        } catch (NoSuchUploadException gone) {
            // Finished or given up before.
        }
    }

    /** Whether the file is there. */
    public boolean exists(String key) {
        try {
            s3.headObject(request -> request.bucket(bucket).key(key));
            return true;
        } catch (NoSuchKeyException missing) {
            return false;
        }
    }

    /** Copies a file out of the store. The target must not exist yet. */
    public void download(String key, Path target) {
        s3.getObject(request -> request.bucket(bucket).key(key), target);
    }

    public void put(String key, Path file, String contentType) {
        s3.putObject(request -> request.bucket(bucket).key(key).contentType(contentType), RequestBody.fromFile(file));
    }

    /** Removes files. Ones that are not there are not an error. */
    public void delete(Collection<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        List<ObjectIdentifier> objects =
                keys.stream().map(key -> ObjectIdentifier.builder().key(key).build()).toList();
        s3.deleteObjects(request ->
                request.bucket(bucket).delete(Delete.builder().objects(objects).quiet(true).build()));
    }

    /** An address the file can be read from, without credentials, for a while. */
    public URI readUrl(String key, Duration validFor) {
        return URI.create(presigner
                .presignGetObject(presign -> presign.signatureDuration(validFor)
                        .getObjectRequest(object -> object.bucket(bucket).key(key)))
                .url()
                .toString());
    }
}

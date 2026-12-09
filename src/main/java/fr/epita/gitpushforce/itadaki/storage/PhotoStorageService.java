package fr.epita.gitpushforce.itadaki.storage;

import java.time.LocalDate;
import java.util.UUID;

import fr.epita.gitpushforce.itadaki.config.ItadakiProperties;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Photos des plats dans RustFS, via le SDK AWS S3 (RustFS est compatible S3).
 * Clés : {@code meals/AAAA/MM/uuid.jpg}. La base ne stocke que la clé.
 */
@Service
public class PhotoStorageService {

    private final S3Client s3;
    private final String bucket;

    PhotoStorageService(S3Client s3, ItadakiProperties properties) {
        this.s3 = s3;
        this.bucket = properties.storage().bucket();
    }

    public String store(byte[] jpeg) {
        var today = LocalDate.now();
        String key = "meals/%d/%02d/%s.jpg".formatted(today.getYear(), today.getMonthValue(), UUID.randomUUID());
        s3.putObject(b -> b.bucket(bucket).key(key).contentType("image/jpeg"), RequestBody.fromBytes(jpeg));
        return key;
    }

    public byte[] load(String key) {
        return s3.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray();
    }

    public void delete(String key) {
        s3.deleteObject(b -> b.bucket(bucket).key(key));
    }
}

package fr.epita.gitpushforce.itadaki.service;

/**
 * Photos des plats dans RustFS, via le SDK AWS S3 (RustFS est compatible S3).
 * Clés : {@code meals/AAAA/MM/uuid.jpg}. La base ne stocke que la clé.
 */
public interface PhotoStorageService {

    String store(byte[] jpeg);

    byte[] load(String key);

    void delete(String key);
}

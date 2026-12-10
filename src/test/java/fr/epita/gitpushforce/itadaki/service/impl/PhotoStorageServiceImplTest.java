package fr.epita.gitpushforce.itadaki.service.impl;

import java.net.URI;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import fr.epita.gitpushforce.itadaki.config.ItadakiProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PhotoStorageServiceImplTest {

    private final S3Client s3 = mock(S3Client.class);
    private final ItadakiProperties props = new ItadakiProperties(
            new ItadakiProperties.Storage(URI.create("http://localhost:9100"), "us-east-1", "itadaki-photos", "k", "s"),
            new ItadakiProperties.OpenFoodFacts(false, null, URI.create("https://world.openfoodfacts.org"), "ua"));
    private final PhotoStorageServiceImpl storage = new PhotoStorageServiceImpl(s3, props);

    @Test
    @SuppressWarnings("unchecked")
    void storeWritesAJpegUnderADatedKeyInTheConfiguredBucket() {
        String key = storage.store(new byte[] { 1, 2, 3 });

        var today = java.time.LocalDate.now();
        assertThat(key).matches("meals/%d/%02d/[0-9a-f-]{36}\\.jpg".formatted(today.getYear(), today.getMonthValue()));

        var consumer = ArgumentCaptor.forClass(Consumer.class);
        verify(s3).putObject(consumer.capture(), any(RequestBody.class));
        var builder = PutObjectRequest.builder();
        consumer.getValue().accept(builder);
        var request = builder.build();
        assertThat(request.bucket()).isEqualTo("itadaki-photos");
        assertThat(request.key()).isEqualTo(key);
        assertThat(request.contentType()).isEqualTo("image/jpeg");
    }

    @Test
    void twoPhotosNeverShareAKey() {
        assertThat(storage.store(new byte[] { 1 })).isNotEqualTo(storage.store(new byte[] { 1 }));
    }

    @Test
    @SuppressWarnings("unchecked")
    void loadReadsTheObjectBytes() {
        var bytes = ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), new byte[] { 7, 8 });
        when(s3.getObjectAsBytes(any(Consumer.class))).thenReturn(bytes);

        assertThat(storage.load("meals/2026/12/x.jpg")).containsExactly(7, 8);

        var consumer = ArgumentCaptor.forClass(Consumer.class);
        verify(s3).getObjectAsBytes(consumer.capture());
        var builder = GetObjectRequest.builder();
        consumer.getValue().accept(builder);
        assertThat(builder.build().key()).isEqualTo("meals/2026/12/x.jpg");
        assertThat(builder.build().bucket()).isEqualTo("itadaki-photos");
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteRemovesTheObject() {
        storage.delete("meals/2026/12/x.jpg");

        var consumer = ArgumentCaptor.forClass(Consumer.class);
        verify(s3).deleteObject(consumer.capture());
        var builder = DeleteObjectRequest.builder();
        consumer.getValue().accept(builder);
        assertThat(builder.build().key()).isEqualTo("meals/2026/12/x.jpg");
    }
}

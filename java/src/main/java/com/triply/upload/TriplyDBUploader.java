package com.triply.upload;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.tus.java.client.TusClient;
import io.tus.java.client.TusUpload;
import io.tus.java.client.TusUploader;
import okhttp3.*;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * TriplyDB File Upload - Java Reference Implementation
 *
 * This class demonstrates how to upload a file to TriplyDB using the TUS protocol.
 * It replicates the functionality from the triplydb-js client library.
 *
 * Usage:
 *     TriplyDBUploader uploader = new TriplyDBUploader(
 *         "https://api.triplydb.com",
 *         "YOUR_API_TOKEN",
 *         "account-name",
 *         "dataset-name"
 *     );
 *     uploader.uploadAndImport("/path/to/file.ttl");
 */
public class TriplyDBUploader {
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final int TUS_CHUNK_SIZE = 5 * 1024 * 1024; // 5MB chunks (same as JS implementation)

    private final String apiUrl;
    private final String token;
    private final String account;
    private final String dataset;
    private final String datasetPath;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    private String jobUrl;
    private String jobId;

    /**
     * Initialize the TriplyDB uploader.
     *
     * @param apiUrl Base URL of the TriplyDB API (e.g., "https://api.triplydb.com")
     * @param token TriplyDB API token
     * @param account Account name
     * @param dataset Dataset name
     */
    public TriplyDBUploader(String apiUrl, String token, String account, String dataset) {
        this.apiUrl = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
        this.token = token;
        this.account = account;
        this.dataset = dataset;
        this.datasetPath = "/datasets/" + account + "/" + dataset;

        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

        this.objectMapper = new ObjectMapper();
    }

    /**
     * Create an upload job in TriplyDB.
     *
     * @param jobConfig Optional job configuration (defaultGraphName, overwriteAll, etc.)
     * @return Job information as JsonNode
     * @throws IOException If job creation fails
     */
    /**
     * Create the dataset if it doesn't exist yet.
     *
     * @throws IOException If the API call fails
     */
    public void ensureDataset() throws IOException {
        String url = apiUrl + datasetPath;

        Request request = new Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer " + token)
            .get()
            .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.code() == 404) {
                String createUrl = apiUrl + "/datasets/" + account;
                System.out.println("Dataset not found, creating: " + dataset);

                ObjectNode body = objectMapper.createObjectNode();
                body.put("name", dataset);

                Request createRequest = new Request.Builder()
                    .url(createUrl)
                    .addHeader("Authorization", "Bearer " + token)
                    .post(RequestBody.create(objectMapper.writeValueAsString(body), JSON))
                    .build();

                try (Response createResponse = httpClient.newCall(createRequest).execute()) {
                    if (!createResponse.isSuccessful()) {
                        String errorBody = createResponse.body() != null ? createResponse.body().string() : "";
                        throw new IOException("Failed to create dataset: " + createResponse.code() + " " + createResponse.message() + " - " + errorBody);
                    }
                    System.out.println("✓ Dataset created: " + dataset);
                }
            } else if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "";
                throw new IOException("Failed to check dataset: " + response.code() + " " + response.message() + " - " + errorBody);
            }
        }
    }

    public JsonNode createJob(Map<String, Object> jobConfig) throws IOException {
        String url = apiUrl + datasetPath + "/jobs";
        
        ObjectNode requestBody = objectMapper.createObjectNode();
        if (jobConfig != null) {
            jobConfig.forEach((key, value) -> {
                if (value instanceof String) {
                    requestBody.put(key, (String) value);
                } else if (value instanceof Boolean) {
                    requestBody.put(key, (Boolean) value);
                } else if (value instanceof Integer) {
                    requestBody.put(key, (Integer) value);
                }
            });
        }

        System.out.println("Creating job at: " + url);
        RequestBody body = RequestBody.create(
            objectMapper.writeValueAsString(requestBody),
            JSON
        );

        Request request = new Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer " + token)
            .post(body)
            .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Failed to create job: " + response.code() + " " + response.message());
            }

            JsonNode jobInfo = objectMapper.readTree(response.body().string());
            this.jobId = jobInfo.get("jobId").asText();
            this.jobUrl = apiUrl + datasetPath + "/jobs/" + jobId;

            System.out.println("✓ Job created: " + jobId);
            return jobInfo;
        }
    }

    /**
     * Upload a file using TUS protocol.
     *
     * @param filePath Path to the file to upload
     * @throws Exception If upload fails
     */
    public void uploadFile(String filePath) throws Exception {
        if (jobUrl == null) {
            throw new IllegalStateException("Job must be created before uploading files");
        }

        File file = new File(filePath);
        if (!file.exists()) {
            throw new IOException("File not found: " + filePath);
        }

        String uploadUrl = jobUrl + "/add";

        System.out.println("Uploading file: " + file.getName() + " (" + String.format("%,d", file.length()) + " bytes)");
        System.out.println("TUS upload URL: " + uploadUrl);

        // Configure TUS client (matching JavaScript implementation)
        TusClient tusClient = new TusClient();
        tusClient.setUploadCreationURL(new URL(uploadUrl));

        // Add authorization header
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + token);
        tusClient.setHeaders(headers);

        // Create TUS upload
        TusUpload upload = new TusUpload(file);

        // Add metadata
        Map<String, String> metadata = new HashMap<>();
        metadata.put("filename", file.getName());
        upload.setMetadata(metadata);

        // Create uploader and upload
        System.out.println("Creating TUS upload...");
        TusUploader uploader = tusClient.createUpload(upload);
        System.out.println("Upload created, location: " + uploader.getUploadURL());

        uploader.setChunkSize(TUS_CHUNK_SIZE);

        // Upload all chunks until completion
        long bytesUploaded;
        int chunkCount = 0;
        do {
            bytesUploaded = uploader.uploadChunk();
            if (bytesUploaded > -1) {
                chunkCount++;
                System.out.println("Uploaded chunk " + chunkCount + ": " + bytesUploaded + " bytes (offset: " + uploader.getOffset() + ")");
            }
        } while (bytesUploaded > -1);

        System.out.println("Final offset: " + uploader.getOffset() + " / " + file.length());

        // CRITICAL: finish() must be called to actually send the buffered data to server
        // For files smaller than chunk size, uploadChunk() buffers data but doesn't send it
        // until finish() is called. Without this, the PATCH request is never sent.
        System.out.println("Finishing upload (sending buffered data)...");
        uploader.finish();

        // Verify upload is complete
        if (uploader.getOffset() != file.length()) {
            throw new IOException("Upload incomplete: uploaded " + uploader.getOffset() + " of " + file.length() + " bytes");
        }

        System.out.println("✓ File uploaded: " + file.getName());
    }

    /**
     * Start the job execution and indexing.
     *
     * @return Updated job information
     * @throws IOException If starting job fails
     */
    public JsonNode startJob() throws IOException {
        if (jobUrl == null) {
            throw new IllegalStateException("Job must be created before starting");
        }

        String url = jobUrl + "/start";
        System.out.println("Starting job and indexing: " + jobId);

        Request request = new Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer " + token)
            .post(RequestBody.create("{}", JSON))
            .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "";
                throw new IOException("Failed to start job: " + response.code() + " " + response.message() + " - " + errorBody);
            }

            JsonNode jobInfo = objectMapper.readTree(response.body().string());
            System.out.println("✓ Job started, indexing in progress");
            return jobInfo;
        }
    }

    /**
     * Poll job status until completion.
     *
     * @param pollInterval Initial polling interval in milliseconds
     * @param maxWait Maximum polling interval in milliseconds
     * @return Final job information
     * @throws IOException If polling fails
     * @throws InterruptedException If thread is interrupted
     */
    public JsonNode waitForJob(long pollInterval, long maxWait) throws IOException, InterruptedException {
        if (jobUrl == null) {
            throw new IllegalStateException("Job must be created before polling");
        }

        long waitTime = pollInterval;
        System.out.println("Waiting for indexing to complete...");

        while (true) {
            Thread.sleep(waitTime);

            Request request = new Request.Builder()
                .url(jobUrl)
                .addHeader("Authorization", "Bearer " + token)
                .get()
                .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    throw new IOException("Failed to get job status: " + response.code() + " " + response.message());
                }

                JsonNode jobInfo = objectMapper.readTree(response.body().string());
                String status = jobInfo.get("status").asText();

                if ("error".equals(status)) {
                    String errorMsg = jobInfo.has("error") && jobInfo.get("error").has("message")
                        ? jobInfo.get("error").get("message").asText()
                        : "Unknown error";
                    throw new RuntimeException("Job failed: " + errorMsg);
                }

                if ("canceled".equals(status) || "finished".equals(status)) {
                    if ("finished".equals(status)) {
                        System.out.println("✓ Indexing complete - data is now queryable");
                    } else {
                        System.out.println("✓ Job " + status);
                    }
                    return jobInfo;
                }

                // Exponential backoff (same strategy as JS implementation)
                waitTime = Math.min(maxWait, waitTime * 3);
            }
        }
    }

    /**
     * Complete workflow: create job, upload file, start indexing, and wait for completion.
     *
     * @param filePath Path to the file to upload
     * @param jobConfig Optional job configuration
     * @return Final job information
     * @throws Exception If any step fails
     */
    public JsonNode uploadAndImport(String filePath, Map<String, Object> jobConfig) throws Exception {
        // Step 1: Ensure dataset exists
        ensureDataset();

        // Step 2: Create job
        createJob(jobConfig);

        // Step 3: Upload file via TUS
        uploadFile(filePath);

        // Step 4: Start indexing
        startJob();

        // Step 5: Wait for indexing to complete
        return waitForJob(500, 10000); // 0.5s initial, 10s max
    }

    /**
     * Complete workflow with no additional configuration.
     *
     * @param filePath Path to the file to upload
     * @return Final job information
     * @throws Exception If any step fails
     */
    public JsonNode uploadAndImport(String filePath) throws Exception {
        return uploadAndImport(filePath, null);
    }

    /**
     * Command-line interface for the uploader.
     *
     * Usage:
     *   java -jar triplydb-uploader.jar \
     *     --file path/to/data.ttl \
     *     --account your-account \
     *     --dataset your-dataset \
     *     --token YOUR_API_TOKEN \
     *     [--api-url https://api.triplydb.com] \
     *     [--default-graph http://example.org/graph] \
     *     [--overwrite-all]
     */
    public static void main(String[] args) {
        try {
            // Boolean flags (no value expected)
            java.util.Set<String> booleanFlags = new java.util.HashSet<>(
                java.util.Arrays.asList("overwrite-all", "merge-graphs")
            );

            // Parse command-line arguments
            Map<String, String> argMap = new HashMap<>();
            for (int i = 0; i < args.length; i++) {
                if (args[i].startsWith("--")) {
                    String key = args[i].substring(2);
                    if (booleanFlags.contains(key)) {
                        argMap.put(key, "true");
                    } else if (i + 1 < args.length) {
                        argMap.put(key, args[++i]);
                    }
                }
            }

            // Validate required arguments
            String file = argMap.get("file");
            String account = argMap.get("account");
            String dataset = argMap.get("dataset");
            String token = argMap.get("token");

            String apiUrl = argMap.get("api-url");

            if (file == null || account == null || dataset == null || token == null || apiUrl == null) {
                System.err.println("Usage: java -jar triplydb-uploader.jar \\");
                System.err.println("  --file <file-path> \\");
                System.err.println("  --account <account-name> \\");
                System.err.println("  --dataset <dataset-name> \\");
                System.err.println("  --token <api-token> \\");
                System.err.println("  --api-url <api-url> \\");
                System.err.println("  [--default-graph <graph-uri>] \\");
                System.err.println("  [--overwrite-all] \\");
                System.err.println("  [--merge-graphs]");
                System.exit(1);
            }

            // Build job configuration
            Map<String, Object> jobConfig = new HashMap<>();
            if (argMap.containsKey("default-graph")) {
                jobConfig.put("defaultGraphName", argMap.get("default-graph"));
            }
            if (argMap.containsKey("overwrite-all")) {
                jobConfig.put("overwriteAll", true);
            }
            if (argMap.containsKey("merge-graphs")) {
                jobConfig.put("mergeGraphs", true);
            }

            // Create uploader and run
            TriplyDBUploader uploader = new TriplyDBUploader(apiUrl, token, account, dataset);
            JsonNode result = uploader.uploadAndImport(file, jobConfig);

            System.out.println("\n✓ Upload completed successfully!");
            System.out.println("Final status: " + result.get("status").asText());

        } catch (Exception e) {
            System.err.println("\n✗ Upload failed: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}

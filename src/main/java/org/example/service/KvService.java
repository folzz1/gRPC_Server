package org.example.service;

import com.example.grpc.CountRequest;
import com.example.grpc.CountResponse;
import com.example.grpc.DeleteRequest;
import com.example.grpc.DeleteResponse;
import com.example.grpc.GetRequest;
import com.example.grpc.GetResponse;
import com.example.grpc.KvServiceGrpc;
import com.example.grpc.PutRequest;
import com.example.grpc.PutResponse;
import com.example.grpc.RangeRequest;
import com.example.grpc.RangeResponse;
import com.google.protobuf.ByteString;
import io.grpc.stub.StreamObserver;
import org.example.repository.TarantoolKvRepository;

import java.util.Base64;

public class KvService extends KvServiceGrpc.KvServiceImplBase {

    private final TarantoolKvRepository repository;

    public KvService() throws Exception {
        this.repository = new TarantoolKvRepository();
    }

    @Override
    public void put(PutRequest request, StreamObserver<PutResponse> responseObserver) {
        try {
            String key = request.getKey();
            byte[] value = request.getValue().toByteArray();

            if (value.length == 0) {
                value = null;
            }

            repository.put(key, value);

            PutResponse response = PutResponse.newBuilder()
                    .setSuccess(true)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }

    @Override
    public void get(GetRequest request, StreamObserver<GetResponse> responseObserver) {
        try {
            var resp = repository.get(request.getKey());
            String raw = resp.toString();

            GetResponse.Builder builder = GetResponse.newBuilder();

            if (raw.contains("__NOT_FOUND__")) {
                builder.setFound(false);
                builder.setHasValue(false);

            } else if (raw.contains("__FOUND_NULL__")) {
                builder.setFound(true);
                builder.setHasValue(false);

            } else if (raw.contains("__FOUND_VALUE__")) {
                ParsedTuple tuple = extractFirstTuple(raw);

                if (tuple != null && tuple.parts.length >= 2) {
                    String base64 = tuple.parts[1].trim();
                    byte[] value = Base64.getDecoder().decode(base64);

                    builder.setFound(true);
                    builder.setHasValue(true);
                    builder.setValue(ByteString.copyFrom(value));
                } else {
                    builder.setFound(false);
                    builder.setHasValue(false);
                }

            } else {
                builder.setFound(false);
                builder.setHasValue(false);
            }

            responseObserver.onNext(builder.build());
            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }

    @Override
    public void delete(DeleteRequest request, StreamObserver<DeleteResponse> responseObserver) {
        try {
            var resp = repository.delete(request.getKey());
            String raw = resp.toString();

            boolean success = raw.contains("__DELETED__");

            DeleteResponse response = DeleteResponse.newBuilder()
                    .setSuccess(success)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }

    @Override
    public void count(CountRequest request, StreamObserver<CountResponse> responseObserver) {
        try {
            var resp = repository.count();
            String raw = resp.toString();

            long count = 0L;

            if (raw.contains("__COUNT__")) {
                ParsedTuple tuple = extractFirstTuple(raw);
                if (tuple != null && tuple.parts.length >= 2) {
                    count = Long.parseLong(tuple.parts[1].trim());
                }
            }

            CountResponse response = CountResponse.newBuilder()
                    .setCount(count)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }

    @Override
    public void range(RangeRequest request, StreamObserver<RangeResponse> responseObserver) {
        try {
            var resp = repository.range(request.getKeySince(), request.getKeyTo());
            String raw = resp.toString();

            if (raw.contains("data = []")) {
                responseObserver.onCompleted();
                return;
            }

            String inside = extractAllTuples(raw);
            if (inside == null || inside.isBlank()) {
                responseObserver.onCompleted();
                return;
            }

            String[] tuples = inside.split("\\], \\[");

            for (String tuple : tuples) {
                String cleaned = tuple.replaceAll("^\\[|\\]$", "");
                String[] parts = cleaned.split(", ");

                if (parts.length < 2) {
                    continue;
                }

                RangeResponse.Builder builder = RangeResponse.newBuilder()
                        .setKey(parts[0]);

                if ("__VALUE__".equals(parts[1]) && parts.length >= 3) {
                    byte[] value = Base64.getDecoder().decode(parts[2].trim());
                    builder.setValue(ByteString.copyFrom(value));
                }

                responseObserver.onNext(builder.build());
            }

            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(e);
        }
    }

    private ParsedTuple extractFirstTuple(String raw) {
        int start = raw.indexOf("[[");
        int end = raw.indexOf("]]", start);
        if (start == -1 || end == -1) {
            return null;
        }

        String inside = raw.substring(start + 2, end);
        String[] parts = inside.split(", ");
        return new ParsedTuple(parts);
    }

    private String extractAllTuples(String raw) {
        int start = raw.indexOf("[[");
        int end = raw.lastIndexOf("]]");
        if (start == -1 || end == -1 || end <= start + 1) {
            return null;
        }
        return raw.substring(start + 2, end);
    }

    private static class ParsedTuple {
        private final String[] parts;

        private ParsedTuple(String[] parts) {
            this.parts = parts;
        }
    }
}
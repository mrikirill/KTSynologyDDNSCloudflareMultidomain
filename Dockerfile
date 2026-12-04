# Use a base image with Gradle 9.8.1 and JDK 21
FROM gradle:9.9.2-jdk21 AS builder
ARG TARGETARCH
ARG APP_VERSION=1.5.0

WORKDIR /workspace

# Install libcurl headers required by Ktor Curl engine
RUN apt-get update && \
    apt-get install -y --no-install-recommends libcurl4-openssl-dev && \
    rm -rf /var/lib/apt/lists/*

COPY . .
RUN chmod +x ./gradlew && mkdir -p /workspace/build_output

# Build based on the target architecture
RUN if [ "$TARGETARCH" = "amd64" ]; then \
        ./gradlew linkReleaseExecutableNative --no-daemon -PtargetPlatform=linuxX64 -PappVersion="$APP_VERSION" && \
        mv build/bin/native/releaseExecutable/KTSynologyDDNSCloudflareMultidomain.kexe /workspace/build_output/KTSynologyDDNSCloudflareMultidomainLinuxX64.kexe; \
    elif [ "$TARGETARCH" = "arm64" ]; then \
        ./gradlew linkReleaseExecutableNative --no-daemon -PtargetPlatform=linuxArm64 -PappVersion="$APP_VERSION" && \
        mv build/bin/native/releaseExecutable/KTSynologyDDNSCloudflareMultidomain.kexe /workspace/build_output/KTSynologyDDNSCloudflareMultidomainLinuxArm64.kexe; \
    else \
        echo "Unsupported TARGETARCH: $TARGETARCH" >&2 && exit 1; \
    fi

# Export stage
FROM scratch
COPY --from=builder /workspace/build_output/ /

# Tooling image for local Android builds. Not a published product image.
# eclipse-temurin:17-jdk-jammy
FROM eclipse-temurin:25-jdk-jammy@sha256:511b1bc3d37a73f53a66a5bb38f15ec4564214eb4db3ecc3dad364352e7429e5

SHELL ["/bin/bash", "-o", "pipefail", "-c"]

ENV ANDROID_SDK_ROOT=/opt/android-sdk \
    ANDROID_HOME=/opt/android-sdk \
    DEBIAN_FRONTEND=noninteractive \
    PATH="${PATH}:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools"

# hadolint ignore=DL3008
RUN apt-get update -yqq \
    && apt-get install -y --no-install-recommends \
        ca-certificates \
        curl \
        git \
        unzip \
        python3 \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home --shell /bin/bash vscode

RUN mkdir -p "${ANDROID_SDK_ROOT}/cmdline-tools/latest" \
    && curl -fsSL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip \
        -o /tmp/cmdline-tools.zip \
    && unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-tools \
    && mv /tmp/cmdline-tools/cmdline-tools/* "${ANDROID_SDK_ROOT}/cmdline-tools/latest/" \
    && rm -rf /tmp/cmdline-tools /tmp/cmdline-tools.zip \
    && yes | sdkmanager --licenses >/dev/null \
    && sdkmanager \
        "platform-tools" \
        "platforms;android-37.1" \
        "build-tools;36.0.0" \
    && chown -R vscode:vscode "${ANDROID_SDK_ROOT}"

USER vscode
WORKDIR /workspaces/mat-aventuras

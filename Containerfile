# Build environment for Homeshelf for Google TV: JDK 17, Gradle and the Android SDK.
FROM docker.io/library/eclipse-temurin:17-jdk-jammy

ARG GRADLE_VERSION=8.10.2
ARG CMDLINE_TOOLS=11076708

ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    GRADLE_USER_HOME=/gradle-home \
    PATH=/opt/gradle/bin:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools:$PATH

RUN apt-get update && apt-get install -y --no-install-recommends curl unzip ca-certificates git \
 && rm -rf /var/lib/apt/lists/*

RUN curl -fsSL -o /tmp/gradle.zip https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip \
 && unzip -q /tmp/gradle.zip -d /opt && mv /opt/gradle-${GRADLE_VERSION} /opt/gradle && rm /tmp/gradle.zip

RUN mkdir -p ${ANDROID_HOME}/cmdline-tools \
 && curl -fsSL -o /tmp/cmd.zip https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip \
 && unzip -q /tmp/cmd.zip -d ${ANDROID_HOME}/cmdline-tools && mv ${ANDROID_HOME}/cmdline-tools/cmdline-tools ${ANDROID_HOME}/cmdline-tools/latest \
 && rm /tmp/cmd.zip \
 && yes | sdkmanager --licenses >/dev/null \
 && sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"

# Emulator and a Google TV image, for testing without a device (see tools/emulator.sh).
# Kept in its own layers so changing it does not redo the SDK download above.
RUN apt-get update && apt-get install -y --no-install-recommends \
      libpulse0 libgl1 libnss3 libx11-6 libxcb1 libxdamage1 libxcomposite1 libxrandr2 libxi6 \
      libxkbfile1 libasound2 libdbus-1-3 libxcursor1 libxfixes3 libxext6 libxrender1 \
 && rm -rf /var/lib/apt/lists/*
ARG TV_IMAGE="system-images;android-36;google-tv;x86_64"
RUN sdkmanager "emulator" "${TV_IMAGE}"

ENV PATH=/opt/android-sdk/emulator:$PATH

WORKDIR /work

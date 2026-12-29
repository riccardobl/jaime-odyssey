FROM eclipse-temurin:21-jre-jammy@sha256:c49679030e6d840bd2ec87f6f0fe4bef44f788db4b80128c2b09f71563aa1a7f
WORKDIR /relay
COPY app/build/ghost-server/ ./
RUN chmod -R a+rX /relay
USER 65532:65532
ENTRYPOINT ["java", "-Xms24m", "-Xmx96m", "-XX:MaxDirectMemorySize=24m", "-XX:ActiveProcessorCount=1", "-XX:+UseSerialGC", "-XX:-UsePerfData", "-XX:+DisableAttachMechanism", "-XX:+ExitOnOutOfMemoryError", "-cp", ".:lib/*", "org.jmonkeyengine.jaimeodyssey.race.GhostServer"]

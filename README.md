# Jaime Odyssey

Jaime Odyssey is a demo built to test jMonkeyEngine's WasmGC backend.

## Run

Use Git and JDK 21. Gradle automatically fetches the latest revisions of
[jMonkeyEngine #3132](https://github.com/jMonkeyEngine/jmonkeyengine/pull/3132)
and [Lemur #127](https://github.com/jMonkeyEngine-Contributions/Lemur/pull/127).

**Desktop**

```sh
./gradlew :platform-desktop:run
```

**Browser**

```sh
./gradlew :platform-web:webImage
cd platform-web/build/web-parts
jwebserver -p 8080
```

Open [localhost:8080](http://localhost:8080/).

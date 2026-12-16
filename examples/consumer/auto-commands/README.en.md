# Automatic Paper commands

Build both examples with JDK 25 from the repository root:

```sh
./gradlew -p examples/consumer/auto-commands verifyDiscovery
```

The project defaults to the development Qavlen version. For local publication,
pass `-PqavlenVerificationVersion` and `-PqavlenVerificationRepository` with the
version and absolute Maven repository path. Each example checks the generated
command index and plugin metadata in its JAR. The plain JAR is for verification;
use Shadow to package Qavlen dependencies for deployment.

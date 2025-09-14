# Swing View Package for Todo List

This module contains a Swing-based View layer decoupled from networking.

## Run (no build tool)

```bash
javac -d out $(find src/main/java -name "*.java")
java -cp out view.App
```

Replace the demo `DemoClient` with your real implementation of `ViewClient` to hook up the network.
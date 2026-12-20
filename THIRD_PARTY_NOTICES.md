# Third-party notices

## llama.cpp

This project builds and uses [llama.cpp](https://github.com/ggml-org/llama.cpp) version `v1.2.0` during the Android build. The source archive is fetched by `scripts/fetch-llama-cpp.sh` and is not committed to this repository.

The JNI/Kotlin bridge in `app/src/main/java/com/arm/aichat` and `app/src/main/cpp/ai_chat.cpp` is based on the official `examples/llama.android` binding from the same project, with Android resource-lifetime and error-handling adjustments.

llama.cpp is distributed under the MIT License:

```text
MIT License

Copyright (c) 2023-2026 The ggml authors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

The Gradle wrapper is distributed by the Gradle project under the Apache License 2.0. AndroidX, Jetpack Compose, Kotlin, and other build dependencies retain their respective licenses.

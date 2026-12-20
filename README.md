# LLM AI Studio

AndroidでGGUFモデルを端末内で動かす、専用UIのローカルLLMチャットアプリです。クラウドAPIやインターネット接続を必要としません。

## できること

- Jetpack Composeのチャット画面（モデルカード、会話バブル、ストリーミング表示）
- Storage Access FrameworkでGGUFモデルを選択
- アプリのプライベート領域へモデルをコピーし、ネイティブのllama.cppで推論
- 生成中の停止、システムプロンプトと最大トークン数の設定
- 前回選択したモデルの復元
- arm64-v8a / x86_64のユニバーサルAPK
- GitHub Actionsによるdebug/releaseビルド
- タグpush時に、署名済みAPKをGitHubリリースへ`gh` CLIで添付

## 動作環境

- Android 9 (API 28)以降
- 64ビットAndroid端末（arm64-v8a）またはx86_64エミュレータ
- モデルとKVキャッシュに十分なRAMがある端末
- ビルド時: JDK 17、Android SDK 35、NDK 29.0.13113456、CMake 3.31.6

モデルはAPKに同梱しません。利用するモデルのライセンスと端末のメモリ容量は、利用者ご自身でご確認ください。小さな量子化GGUFモデルから試すことをおすすめします。

## ローカルビルド

```bash
# llama.cppの固定バージョンをthird_partyに取得（Gitには保存しない）
bash scripts/fetch-llama-cpp.sh

# Android SDKを設定済みの環境で
./gradlew :app:assembleDebug --no-daemon
```

生成物:

```text
app/build/outputs/apk/debug/app-debug.apk
```

ADBでインストールする場合:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Android Studioで開く場合は、先に`scripts/fetch-llama-cpp.sh`を実行してください。`local.properties`に` sdk.dir`を設定するか、`ANDROID_HOME`を設定してください。

## 使い方

1. アプリを起動し、**GGUFを選択**をタップします。
2. `.gguf`ファイルを選ぶと、端末内の`files/models`へコピーされます。コピー中は進捗を表示します。
3. 読み込みが完了するまで待ちます。大きなモデルでは数分かかることがあります。
4. メッセージを入力して送信ボタンをタップします。応答はトークン単位で表示される場合があります。
5. 生成中に停止ボタンを押すと、生成を停止できます。
6. 右上の歯車からシステムプロンプトと最大トークン数を変更できます。システムプロンプトの変更は、**モデルの再読み込み後に適用**されます。

モデルを選択するとアプリのプライベート領域にコピーされるため、`READ_EXTERNAL_STORAGE`や`WRITE_EXTERNAL_STORAGE`などの権限は要求しません。アプリには`INTERNET`権限も付与していません。

## GitHub Actions

`.github/workflows/android.yml`が次のジョブを実行します。

- Pull Request / 手動実行: `assembleDebug`でAPKをビルド
- `v*`タグpush: 署名用シークレットを確認し、`assembleRelease`で署名済みAPKをビルド
- `apksigner verify`で署名を検証
- `gh release create` / `gh release upload`でAPKをリリースに設置

リリースの事前準備は[RELEASE.md](RELEASE.md)を参照してください。署名用キーストアやパスワードをリポジトリにコミットしないでください。

## native依存関係

- [llama.cpp](https://github.com/ggml-org/llama.cpp) `v1.2.0`
- ソースアーカイブのSHA-256を`scripts/fetch-llama-cpp.sh`で検証
- Android向けのJNIブリッジは、llama.cpp公式のAndroidサンプルをベースに、リソース解放とエラー処理を調整して使用
- 詳細は[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

## 主な構成

```text
app/src/main/java/com/python121212/llmaistudio/  # Compose UIとViewModel
app/src/main/java/com/arm/aichat/               # llama.cpp JNI/Kotlinブリッジ
app/src/main/cpp/                               # Android native build
.github/workflows/android.yml                   # CI / signed release
scripts/fetch-llama-cpp.sh                      # pinned native source fetch
```

## 注意

ローカル推論は端末のCPUとメモリに大きく依存します。大規模モデルを読み込むと、端末が再起動したりアプリが強制終了したりする場合があります。モデルを読み込む前に、利用可能なメモリを確認してください。

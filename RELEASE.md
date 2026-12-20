# Release signing and APK publication

このリポジトリの`android.yml`は、`v*`タグがpushされたときに署名済みのユニバーサルAPKをビルドし、GitHubリリースへアップロードします。**キーストア、キーパスワード、ストアパスワードをGitにコミットしないでください。**

## 1. リリース用のキーストアを作成

開発者自身のPCで、JDKの`keytool`を使って作成します。以下の例はパスワードを対話的に入力する形で、チャットやソースコードにパスワードを残さないようにします。

```bash
read -rsp "Keystore password: " STORE_PASSWORD; echo
read -rsp "Key password: " KEY_PASSWORD; echo
read -rsp "Key alias: " KEY_ALIAS; echo

keytool -genkeypair -v \
  -storetype JKS \
  -keystore release.keystore \
  -alias "$KEY_ALIAS" \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$STORE_PASSWORD" -keypass "$KEY_PASSWORD" \
  -dname "CN=LLM AI Studio, OU=Mobile, O=Python121212, L=Osaka, ST=Osaka, C=JP"
```

キーストアとパスワードは、今後同じアプリIDで更新インストールするために必要です。紛失すると同じ署名で更新できなくなるため、適切に保管してください。

## 2. GitHub Actions Secretを設定

GitHubの **Settings → Secrets and variables → Actions** で、次の4つを登録します。値をこの会話に貼り付ける必要はありません。

| Secret名 | 値 |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | `release.keystore`をBase64エンコードした文字列 |
| `RELEASE_KEYSTORE_PASSWORD` | キーストアのストアパスワード |
| `RELEASE_KEY_PASSWORD` | キーのパスワード |
| `RELEASE_KEY_ALIAS` | キーエイリアス |

Base64はLinux/macOSで次のように作成できます。

```bash
# Linux
base64 release.keystore > release.keystore.base64

# macOS（異なる引数形式の場合）
base64 -i release.keystore -o release.keystore.base64
```

GitHub CLIを使う場合も、値をチャットに書かずにファイル/標準入力から設定できます。

```bash
gh secret set RELEASE_KEYSTORE_BASE64 < release.keystore.base64
read -rsp "Store password: " STORE_PASSWORD; echo
printf '%s' "$STORE_PASSWORD" | gh secret set RELEASE_KEYSTORE_PASSWORD
read -rsp "Key password: " KEY_PASSWORD; echo
printf '%s' "$KEY_PASSWORD" | gh secret set RELEASE_KEY_PASSWORD
read -rsp "Key alias: " KEY_ALIAS; echo
printf '%s' "$KEY_ALIAS" | gh secret set RELEASE_KEY_ALIAS
```

現在のArenaのGitHub連携からはActions Secretの参照権限が得られない場合があります。その場合は、上記のGitHub画面から設定してください。シークレットを設定する前にタグをpushすると、ワークフローは署名を作成せずに失敗し、未署名APKのリリースは公開しません。

## 3. mainへマージしてタグを打つ

アプリのコードを`main`へマージした後、リリースバージョンのタグをpushします。

```bash
git tag v1.0.0
git push origin v1.0.0
```

タグpushをトリガーに、GitHub Actionsが以下を行います。

1. 固定バージョンのllama.cppとAndroid SDK/NDKを準備
2. `:app:assembleRelease`でAPKをビルド
3. `apksigner verify --verbose`で署名を検証
4. `gh release create`（既存リリースなら`gh release upload --clobber`）でAPKを添付

リリースに添付されるファイル名は次の形式です。

```text
LLM-AI-Studio-v1.0.0-universal.apk
```

リリース後は、GitHubのリリースページまたは次で確認できます。

```bash
gh release view v1.0.0
```

## 手動でdebugビルドを確認

```bash
gh workflow run android.yml --ref main
```

署名シークレットはタグビルド時のみ使用されます。Pull Requestのdebugビルドでは使用しません。

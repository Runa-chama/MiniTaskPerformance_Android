# MiniTask Perf (Android)

Windows 10/11 用軽量タスクマネージャー [MiniTask](https://github.com/Runa-chama/MiniTask) の
リモート パフォーマンス表示用 Android アプリ。

同一 LAN / VPN 内で MiniTask を実行している PC のパフォーマンスタブ
(CPU / メモリ / ディスク / ネットワーク / GPU / NPU) を、
Android アプリから表示します。

## 機能

- 接続先管理: 名前 / ホスト / ポート / トークンを登録・編集・削除
- 接続テスト: `GET /api/v1/ping` で相手 PC との接続を確認
- パフォーマンスタブ: MiniTask と同じ 6 タブ構成
  - CPU: 利用率 / 速度 / コア数 / 温度 / キャッシュ / プロセス数 など
  - メモリ: 使用中 / 利用可能 / コミット済み / キャッシュ済み など
  - ディスク: 読み取り / 書き込み速度 / アクティブ時間 / SMART 健康状態
  - ネットワーク: アダプターごとの受信 / 送信 / IP / Wi-Fi 情報
  - GPU: 使用率 / メモリ / エンジン種別ごとの使用率
  - NPU: 使用率 / メモリ / エンジン種別ごとの使用率
- 通信量の最適化
  - `If-None-Match` / `ETag` による 304 Not Modified
  - 取得間隔を相手の更新間隔 (`interval_ms`) に合わせる
  - `Accept-Encoding: deflate` による JSON 圧縮
- 設定: 更新間隔 / グラフ補間 / 温度単位 (°C / °F)

## 使い方

### 1. PC 側 (MiniTask)

1. MiniTask を起動し、「設定」→「リモート」を開く
2. 「パフォーマンス情報を公開する」を有効にする
3. 「LAN からの接続を許可する」を有効にする
4. ポート (既定 `47777`) とトークンを確認する
5. 必要に応じて「Windows ファイアウォールに規則を追加」を押す

### 2. Android 側

1. アプリを起動し、「接続先」タブを開く
2. 「QR」を押して PC 側 MiniTask のリモート設定に表示される QR コードをスキャンする
   - 手動で登録する場合は「追加」を押して PC の情報を登録する
     - 名前: 分かりやすい名前 (例: "ゲーミング PC")
     - ホスト: PC の IP アドレスまたはホスト名
     - ポート: MiniTask のリモートポート (既定 `47777`)
     - トークン: MiniTask の「リモート」設定に表示されるトークン
3. 「接続テスト」で接続を確認する
4. 「パフォーマンス」タブでデータを表示する

## v0.3.x からの更新方法

v0.4.0 で署名鍵を交換したため、v0.3.x から上書き更新はできません。
次の手順で入れ直してください。

1. 旧版 (v0.3.x) をアンインストールする
2. v0.4.0 以降の APK をインストールする
3. 接続先を再登録する (トークンは MiniTask のリモート設定で確認できる)

## 署名情報

v0.4.0 以降の APK は次の証明書で署名しています。

- コモン名: CN=MiniTask Perf, OU=Runa-chama, O=Runa-chama, L=Tokyo, C=JP
- SHA-256 フィンガープリント:
  `D5:DD:BF:1A:B1:76:45:50:DF:73:E5:DD:81:CC:0B:70:E7:42:42:B6:BE:F0:50:58:96:9E:5F:D5:27:FE:BC:B8`

v0.1.0 〜 v0.3.10 は旧証明書で署名しています。現行の鍵は v0.4.0 以降ののみです。

## ビルド

### 必要条件

- JDK 17 以上
- Android SDK (platform 35, build-tools 35.0.0)
- Gradle 8.14 (wrapper に含まれる)

### ビルド手順

```bash
# リリース APK をビルド
./gradlew assembleRelease

# デバッグ APK をビルド
./gradlew assembleDebug
```

成果物は `app/build/outputs/apk/release/app-release.apk` にできます。

### 署名

リリース APK は `minitask_perf.jks` で署名されます。
パスワードは `keystore.properties` に記載されています。
GitHub Actions では Secrets (`KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`) から復元します。

## プロトコル

MiniTask のリモート プロトコル (v1) に準拠します。

- `GET /api/v1/ping`: 接続情報 (`RemoteInfo`)
- `GET /api/v1/perf`: パフォーマンス スナップショット (`PerfEnvelope`)
- 認証: `Authorization: Bearer <token>`
- 条件付きリクエスト: `If-None-Match: "<seq>"` → 304 Not Modified
- 圧縮: `Accept-Encoding: deflate` → `Content-Encoding: deflate`

## ライセンス

MIT License とします。

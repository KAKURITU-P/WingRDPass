# WingRDPass

[English](README.md) | [ポータル](https://kakuritu-p.github.io/W2IN-Family/)

Android 上でローカル TCP と Bluetooth RFCOMM の間で生バイトを中継する暁定ビルドです。TCP 入出力をペアリング済み Bluetooth 機器と橋渡ししたい場合の転送確認に使えます。

- **こんな用途に**: ローカル TCP（`127.0.0.1:3390`）と Bluetooth RFCOMM の間でバイト列を中継/確認したい方。
- **できること**: 2つの中継モード（TCP→BT RFCOMM / BT RFCOMM→TCP）、フォアグラウンドサービス、固定 SPP UUID、透過的な全二重中継。
- **状態**: 暁定ビルド（pre-release のみ）。認証付きの汎用転送基盤ではありません。

## はじめに

- **ダウンロード**: [Releases](https://github.com/KAKURITU-P/WingRDPass/releases)（この更新時点では pre-release のみ。正式版リリースはありません）
- **動作環境**: Android 9（API 28）以降。RFCOMM 中継に対応した Bluetooth
- **ライセンス**: Apache License 2.0

このビルドは暫定版で、転送確認を目的としています。Releases ページから適切な APK 配布物を選び、インストール前に確認してください。

## 概要

WingRDPass は、バイト中継の挙動を確認するための 2 つのモードを提供します。

- **TCP -> BT RFCOMM**: `127.0.0.1:3390` で待ち受け、保存済みのペアリング済み Bluetooth デバイスへ接続し、双方向にバイトを中継します。
- **BT RFCOMM -> TCP**: Bluetooth RFCOMM の相手を待ち受け、`127.0.0.1:3390` へ接続し、双方向にバイトを中継します。

この暫定ビルドでは、Bluetooth 側のペイロードプロトコルは意図的に透過です。

## 主な機能

- **2つの中継モード**: TCP→RFCOMM と RFCOMM→TCP。
- **フォアグラウンドサービス**: 自動再接続付きのフォアグラウンド bridge サービスとして動作します。
- **固定 SPP UUID**: `6f4f95b4-3d6d-4c1e-9f38-7b0d93d0a501` を使用します。
- **ローカル TCP ポート**: TCP 側に `127.0.0.1:3390` を使用します。

## 互換性

| 項目 | 内容 |
| --- | --- |
| OS | Android 9+（API 28）、target/compile SDK 34 |
| Bluetooth | 選択したモードに応じた、ペアリング済み Bluetooth デバイス / RFCOMM 相手 |
| ローカル TCP | `127.0.0.1:3390` |
| この暫定ビルドで未実装 | Bluetooth HID および他の WingRDPass モード |

## 使い方

1. Releases から APK をダウンロードしてインストールし、必要な Bluetooth 権限を許可します。
2. 中継モードを選択します。
3. **TCP -> BT RFCOMM** の場合は、先に接続先 Bluetooth デバイスをペアリング/選択してから bridge を開始します。
4. **BT RFCOMM -> TCP** の場合は、bridge を開始してから Bluetooth RFCOMM 側の相手から接続します。
5. 選択したモードの TCP 側として、ローカル TCP エンドポイント（`127.0.0.1:3390`）を使用します。

## セキュリティと制限

- **暫定 / pre-release 状態**: このリポジトリは現在、中継確認用の暫定 RFCOMM ビルドを提供しています。挙動や範囲は変更される可能性があります。
- **Bluetooth HID なし**: Bluetooth HID や他の予定モードはこのビルドでは未実装です。
- **透過ペイロード**: ペイロードのバイト列はそのまま中継されます。この暫定中継はアプリケーション層の認証やペイロードプロトコルを追加しません。
- **ローカル TCP 公開範囲**: TCP 側は `127.0.0.1:3390` にバインドします。ローカルエンドポイントを認証済みの公開インターフェースとして扱わないでください。

## 関連プロジェクト

- [W2IN Family ポータル](https://kakuritu-p.github.io/W2IN-Family/)
- [W2In](https://github.com/KAKURITU-P/W2In)
- [SWingRDP](https://github.com/KAKURITU-P/SWingRDP)

## ドキュメントと開発

- [LICENSE](LICENSE)
- ビルド: `.\gradlew.bat testDebugUnitTest assembleDebug`（デバッグ APK: `app\build\outputs\apk\debug\app-debug.apk`）

リリース署名は `local.properties` のプロジェクト設定（`WINGRDP_RELEASE_STORE_FILE`、`WINGRDP_RELEASE_STORE_PASSWORD`、`WINGRDP_RELEASE_KEY_ALIAS`、`WINGRDP_RELEASE_KEY_PASSWORD`）を使用します。署名用秘密情報はコミットしないでください。

## ライセンスと帰属

Apache License 2.0。[LICENSE](LICENSE) を参照してください。

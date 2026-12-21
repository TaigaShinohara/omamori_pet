# Omamori Pet

Android スマホ、Wear OS アプリ、文字盤を含むプロジェクトです。

## ローカル署名

専用鍵は 1Password の「omamori_pet / Android署名 / 現役」に保管しています。
証明書の SHA-256 は `13647521654d138ee7a49bc20e3b0b6f659102d6effb2ff94662a43ca4d8a5f0` です。

鍵と署名設定を `.local/omamori_pet.keystore` と `.local/signing.properties` に復元すると、各 Android モジュールは証明書を照合して署名します。両方がない環境では従来どおり既定の署名設定を使用します。秘密値は Git に追加しないでください。

異なる署名の既存アプリには上書きできません。削除と再インストールではアプリ内データが失われる可能性があります。

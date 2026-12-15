# 端末AI（Gemini Nano）の組み込み設計

v1.1.0（2026-12-07）で、アイデアホリホリで実機実証された「端末AI組み込み
ガイド」の設計を Kotlin ネイティブ側へ移植した。正本コードは
`mobile/src/main/kotlin/com/omamoripet/mobile/ai/CalmAdvisorEngine.kt`。

## 構造

```
画面（ホームの「ひとこと」／設定の健康データ画面の「準備する」）
  ↓
MobileRepository（aiBackendStatus を状態に保持）
  ↓
GeminiNanoAdvisorEngine（状態機械＋リトライ＋タイムアウト＋診断保全）
  ↓ 成功したら採用、例外・失敗は例外にせず Template へ倒す
NanoTextClient（抽象） ← MlKitNanoTextClient（ML Kit GenAI Prompt）
TemplateCalmAdvisorEngine（ルールベースの定型文・常時フォールバック）
```

## 状態機械の要点（ガイド準拠）

- タイムアウト: 状態確認 6秒 / 生成 18秒 / モデルDL 120秒。
- **probe**: 状態確認が例外・タイムアウトで取れない端末でも、生成を直接
  1回試し、成功したら「利用可」に昇格させる（状態APIだけ壊れている端末が
  実在する）。
- **1回だけ再試行**: 生成の例外（AICore 初回初期化失敗が多い）は1秒待って
  再試行。空応答は失敗として扱う。
- **通常フローでモデルを勝手に DL しない**。DL は設定画面の「準備する」
  （prepareGeminiNano）からのみ。
- **定型文は新しい中身がないと空**を返し、ホームはひとことのカードを出さない
  （今日の深呼吸の記録か、深呼吸中の呼吸のこつがあるときだけ文になる）。
  更新ボタンは、端末AIで言葉が変わり得るとき（`canRegenerateAdvice`）だけ出す。
- **失敗理由の保全**: `lastGenerationErrorDetail()` に「発生箇所: 例外クラス:
  メッセージ」（300字まで）を残す。調査とテスト用で、画面には出さない。
  ユーザー向けの文面に生エラーは出さない。以前あった設定の「生成を試す」
  （verifyGeneration）は、使えない端末にも出て迷わせるため、2026-12-15 に廃止した。

## 設定（健康データ画面）の端末AIの行

2026-12-15 に、使えない端末では行ごと出さないように整理した。

1. 使える（準備済み）：行を出し、状態の文だけを添える
2. DL可能：行に「準備する」ボタンを出す。準備中は進行中の表示、失敗したら失敗の文
3. 使えない（標準の言葉でお届け中）：行を出さない（準備中・準備に失敗した直後を除く）

## ★最重要のビルド設定

`mobile/build.gradle.kts` の release で **R8 を明示 OFF**
（`isMinifyEnabled = false` / `isShrinkResources = false`）。
R8 が ML Kit GenAI のクラスを変換すると AICore 連携が壊れ、実機で生成だけが
静かに失敗する（ホリホリで実踏み済み。デバッグビルドでは再現しない）。
minSdk は 26（要件を満たす）。

## テスト

`GeminiNanoAdvisorEngineTest`（フェイク NanoTextClient で状態機械を検証）:
probe 昇格、初回失敗→再試行成功、DL可能時は通常フローで生成もDLもしない、
空応答の扱い、状態確認タイムアウト→probe、prepare。
実機なしで全て回る（`./run-tests.sh`）。

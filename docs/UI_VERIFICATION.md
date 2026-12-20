# 納品前の画面確認（エミュレーターなし）

2026-11-23 に採用した全プロジェクト共通の基準：主な画面は、渡す前に JVM 上で確認する。
スクリーンショットテスト（Roborazzi）と Robolectric の遷移・ロジックテストで、
実機なしでもレイアウト崩れ、切れ、遷移の壊れを見つける。
体の感覚で確かめる項目は、実機確認の待ち列に残す。

段階的な実行（2026-11-24 の決定）：作業の途中は、ロジック・単体テストと、
その回で変えた画面のスクリーンショットテストだけを実行する。
全画面の撮影は、納品前の最後に 1 回だけ行う。

2026-12-07（v1.1.0）に旧ブランチから `master` へ移し、golden を撮り直した。
2026-12-13 の監査で、golden にページ背景がなく、実機と違う見え方で、
データも実際には起こらない組み合わせだったため、撮影条件を直した。

## 実行方法

この Mac（Gradle プラグインを使う）：

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home
./gradlew --no-daemon :mobile:verifyRoborazziDebug :wear:verifyRoborazziDebug   # golden と照合
./gradlew --no-daemon :mobile:recordRoborazziDebug :wear:recordRoborazziDebug   # golden を撮り直す
```

golden の置き場は、各モジュールの `build.gradle.kts` の `roborazzi { outputDir }` で
`src/test/screenshots` にしてある。`ANDROID_HOME` は `local.properties` がない
作業ツリー（git worktree など）では別に指定する。

ビルド用 VM（メモリが少なく、Gradle の daemon と test worker が落ちる環境）：

```sh
./run-tests.sh           # 全モジュールを golden と照合
./run-tests.sh record    # golden を撮り直す
./run-tests.sh mobile    # 片方だけ（または wear）
```

`run-tests.sh` は Gradle でコンパイルし、JUnitCore を小さな JVM 1 つで動かす。
`-Droborazzi.output.dir` と `user.timezone=Asia/Tokyo` も渡し、
VM 全体のビルドロック（`with-build-lock.sh`）の下で動く。

## 撮影の条件

- **ページ背景**：実アプリと同じ構成にしてから撮る。
  - Mobile：`MobileScreenshotTest` の `AppSurface`（`OmamoriM3Theme` ＋ `background` の `Surface`。
    `MainActivity` の `Scaffold` と同じ）。上部バーと下のナビゲーションは golden に含まれない。
  - Wear：`MainActivity` と同じ `AppScaffold` ＋ `SwipeDismissableNavHost`。常時ダークの背景になる。
    画面は丸形に切り抜く。
- **実際に起こり得るデータ**：テストの状態は、アプリで同時に起こる値の組み合わせにする
  （例：心拍が届いている「おだやか」は、静止確認・装着・同期時刻もそろえる）。
  ひとことカードの定型文は `TemplateCalmAdvisorEngine` から作る。
- **再現性**：時刻帯は `Asia/Tokyo`。Wear の時刻表示は時計を固定する。
  呼吸画面は時計を途中で止めて撮る。通常の動き（`*_motion`）は描画の時計（`mainClock`）も手で進め、
  動きを減らす設定は残り秒数が出る状態を撮る。
- **監査の条件の代表**：標準の golden に次だけを足してある。件数は増やしすぎない。
  - 日本語・ダーク（Mobile）：`qualifiers = "+ja-night"`
  - 日本語・狭い幅＋文字 1.3 倍（Mobile）：`qualifiers = "+ja-w360dp-h800dp", fontScale = 1.3f`
  - 文字拡大の下限（Mobile）：320dp・文字 1.5 倍と 2.0 倍。欠けや割れは画像だけでなく、文字の行数と行数の上限を超えていないか（`didExceedMaxLines`・`didOverflowHeight`）でも確かめる。`didOverflowWidth` は誤検出が多いので使わない
  - 日本語の丸画面（Wear）：227dp と、192dp ＋文字 1.3 倍

画面を足すときは、Mobile は `AppSurface`、Wear は `WearScreenshotTest` の `capture` を使う。
撮った画像は、必ず開いて目で確かめる。

## 確認している範囲

mobile（`mobile/src/test/kotlin/com/omamoripet/mobile/ui/`）：
- `MobileScreenshotTest`（Roborazzi、SDK 35、411x891dp）
  - ホーム：ウォッチなしの最初の画面（ひとことなし）、ウォッチ連携の「おだやか」、長いひとことと Health Connect の案内、
    余裕が少ない日と体の変化の日（理由を開いた状態）。
    記録した直後と深呼吸中（日本語）。あわせて、同じ語が 1 回だけ出ること、顔の押せる範囲（64dp 以上）、
    未装着では数値といつもの心拍の行が出ないこと、状況の案内が一度に 1 枚であることも確かめる。
    ウォッチなしでは、見出しと説明のあいだに Health Connect の安静時心拍の行が入らないことと、320dp・文字 2.0 倍（日本語）で欠けないことを確かめる。
    初回に「持っている」と答えて未接続の人にも新しい見出しが出て、「つなぐ」の案内と並んでもウォッチなし向けの文言が出ないことも確かめる。
    ひとことは、今日の記録からの定型文（日本語・ライト）、端末AIの言葉（ダーク）、更新中（ライト）を撮り、中身がないとき（端末AIなし・準備中・準備失敗・生成待ち）に何も出ないこと、
    広い画面で補助がないとき主役が中央に来ることを確かめる。
    320dp・文字 1.5 倍では、「じっと · いつもは」の行が 2 行になってもアイコンが離れず、読み上げが 1 つのままであることも確かめる。
    320dp・文字 2.0 倍（日本語）では、主ボタンが余白を詰めて 1 行に収まり、どの文字も欠けないことを確かめる。
  - 気持ちの詳細：ウォッチの記録が届く前（時間軸は出さず、深呼吸の行と出し方の案内）、ウォッチの記録があるときの時間軸（静止・動き・未装着の帯といつもの心拍の破線。日本語のライトとダーク）。
    ウォッチがない人と、記録から 1 日を過ぎた記録には、案内が出ないことを確かめる（golden なし）。
    英語の 320dp・文字 1.5 倍では、時刻「2:45 PM」が割れず、時刻の段が分かれることを確かめる。
  - 設定：既定（ウォッチなし）、ウォッチがある場合の通知の行と回数の選択肢（通常と、320dp・文字 1.5 倍・2.0 倍）、健康データの画面と答え合わせ（英語・ライトと日本語・ダーク。日本語は端末AIを準備できる状態）、見本の画面（日本語、「静止中に高め」を選んだ状態）。
  - ウォッチをつなぐ：手順 1〜3（英語の手順 1、日本語の手順 1・2、日本語ダークの手順 3）、完了、320dp・文字 2.0 倍の手順 1。「もう一度確かめる」で先へ進めないときに「まだ…」を返すこと。
  - きろく：空、この 7 日（顔と点の説明を含む）。英語の 320dp・文字 2.0 倍で曜日が欠けないこと（golden なし）。
  - 初回案内（4 ページ）：入口、ウォッチの有無の質問、使い方の 3 つ、試し呼吸の前と後（日本語）。使い方の 3 つと試し呼吸の後は 320dp・文字 2.0 倍も撮る。2 ページ目で「もどる」「スキップ」が欠けないこと（golden なし）。
  - 監査の条件：ホーム・呼吸・きろく・設定の日本語ダークと、狭い幅＋文字 1.3 倍。
  - 呼吸の通常の動き：日本語のライトとダーク。読み上げの文と、秒数の有無も確かめる。
- `MobileLineBreakTest`（Robolectric、日本語・320dp・文字 2.0 倍。一部 1.5 倍）：設定の 3 画面の項目名・見出し・選択肢・ボタン、
  ウォッチがないときの通知の案内、初回案内の最後の題とボタン、「ウォッチをつなぐ」の手順の見出しとボタンが、文言で決めた切れ目だけで折り返し、欠けないこと。
  字単位の改行（SDK 30）と文節改行（SDK 35）の両方で確かめる。
- `MobileNavigationTest`（Robolectric）：初回案内の「次へ」で質問に進む、4 ページを通って最初の深呼吸を始められる、
  ホームの「1-min Breath」で呼び出しが起きる、「取り消す」で直近の記録が消えてチェックの顔を押しても増えない、
  設定の通知の操作がウォッチのある人にだけ出る、通知の回数を名前で選ぶと値が保存される、行から健康データと見本の画面を開く、
  端末AIの行はできることがあるときだけ出る、見本を選んだときだけ「「ホーム」で見る」が出る、通知欄のつなぎ方の入口は心拍が一度届くまで出る。
- `data/WatchSetupTest`：ウォッチの状況から次の一手が決まること、古い心拍や空の心拍を接続とみなさないこと、一度届いたあとは入口を出さないこと。

wear（`wear/src/test/kotlin/com/omamoripet/wear/`）：
- `ui/WearScreenshotTest`：起動直後のホーム（英語、227dp）と、日本語の丸画面のホーム
  （おだやか・待機中・心拍が高め・心拍がかなり高め・気持ちの記録直後）、呼吸（通常の動きと
  動きを減らす設定の両方）、完了（心拍が下がった場合と下がらなかった場合。227dp と 192dp ＋文字 1.3 倍）、1 時間休止した後、目安の計測中と
  測れない設定、振り返り用の計測の入り切り。完了は「もどる」が丸画面に収まることと、ねぎらいの言葉が 1 回だけであることも、ホームは同じ意味の
  文言を重ねないことと状態の見出しが残ることも、状況の文が押せない部品に入っていないことも確かめる。
- `tile/OmamoriTileColorTest`：タイルは描画できないため、組み立てたレイアウトから色と文を読み出し、
  テーマの値のままであることと、待機中と未装着で出る行を確かめる。
- `watchface/WatchFaceColorTest`：ウォッチフェイスは描画できないため、`watchface.xml` とプレビューの色が
  テーマ（とペットの固有色）の値であること、ハートが Wear ホームと同じ `onSurfaceVariant` であること（常時表示でも 3:1 以上）、常時表示の文字が黒地で 4.5:1 以上であることを確かめる。
  見え方は実機で確かめる。

まだ golden にない状態：設定の「早める条件を見る」を開いた状態と Health Connect が使えない端末。
これらを直すときは、ケースを足してから確認する。

## UI カタログの照合

パーツを追加・削除・改名したら、`docs/UI_CATALOG.md` も同じ変更で直し、次を実行する。

```bash
./scripts/check_ui_catalog.sh
```

「パーツ一覧」の表と「実装の場所：」の行に書いたファイルと識別子が、コードに実在するかを調べる。
「### パーツ名」の節の有無と、パーツ名か識別子で実装にたどれるかも確認する。
説明の文章の正しさは確かめないので、実装と読み合わせる。

## 環境についての注記

- Robolectric は 4.14.1 に固定する：4.18.1 の SDK 35 用 android-all（`14663667-2-i7`）は、
  ビルド用 VM でネイティブ描画が止まった（"Unable to find static field mNativePtr"）。
  4.14.1 ＋ Roborazzi 1.79.0 は動く。
- Robolectric の android-all は、`.local/robolectric-deps/` があれば先に取得したものを
  オフラインで使う（`robolectric.offline=true`）。ない場合は、`OMAMORI_MIRROR` があれば
  ローカルのミラー、なければ通常の取得先を使う（各 `build.gradle.kts` の testOptions）。
- Roborazzi のルールは `None` にして、`onRoot().captureRoboImage()` を明示的に呼ぶ。
  ルール任せの LastImage / AllImage は、この構成では "captureRoot is required" で失敗する。
- Wear の単体テストは、一度 Gradle のテスト実行でマニフェストと設定を生成する必要がある
  （`./build.sh :wear:testDebugUnitTest`）。その後は `run-tests.sh` だけで動く。
- 日本語の文節改行（`LineBreak` の `WordBreak.Phrase`）は、Robolectric 4.14.1 では SDK 35 の描画だけが
  実機に近い。SDK 34 は文節の区切りがほとんど効かず、SDK 30 は無視して字単位になる。
  golden は SDK 35 で撮る。Android 12 以前の見え方は、`@Config(sdk = [30])` を付けた一時テストで
  撮って見比べる（golden には足さない）。端末ごとの文節改行と、`\u2060` を含む文言の
  TalkBack の読み上げは実機で確かめる。

## 「呼吸する切り絵」の追加検証（2026-12-20）

- `MobileScreenshotTest.paperGrid_light` と `paperGrid_dark` は、上から春・夏・秋・冬、左から早朝・朝・昼・夕方・夜・深夜を並べる。5種類の体色を順に配置して背景との境界を比較する。状態を再現する画面ではなく、外見を比べるための見本。
- `expandedHomeWithSleep` は幅960dpで、睡眠カードがペットの右側にあることも検証する。ペインを分ける境界はアプリと共通の `ExpandedHomeWidth`。操作テスト `PaperExperienceTest` でも幅に応じて同じ分岐を通す。
- `paperLauncherMasks` は丸型、角丸、テーマ用の単色を比較する。テーマ用はアダプティブアイコンの中央72/108だけを表示する。`paperTextContrast` は両テーマの主要な文字と背景の組み合わせを4.5以上で照合する。
- `PaperLifecycleTest` は時刻、日付、タイムゾーンの変更通知と復帰、仮想重力センサーの左右の変化、連打、5秒経過時と動きの軽減時の登録解除を検証する。
- `OmamoriTileColorTest` は円形192dp・227dpのタイルからの遷移先と深呼吸を開く引数を検証する。`WatchFaceColorTest` は常時表示での三層の非表示と文字のコントラストをXMLで照合する。OSの文字盤選択、タイル追加、ペアリング、TalkBackの音声は別途エミュレーター上で確認する。

# UIカタログ：お守りペット（Omamori Pet）

- 最終更新：2026-12-15（専門用語を言い換え、`HeroStatusCard` の心拍を「心拍 80 bpm」にして差の数値を外した。`DayReserveCard`・`HealthConnectRecoveryCard` などの文言も更新。スマホの「デモ」を「見本」にそろえた。）。2026-12-15（設定を「緑は押せない見出し、押すものは行」にそろえ、健康データと見本を別の画面に分けた。`SettingsNavigationRow`・`SettingsSubScreen`・`AlertAmountChoices` を足し、`SettingsThresholdSlider` と `CollapsibleSectionHeader` を廃止した。`SectionHeader`・`DemoModeFilterGroup`・`HealthDataItem`・`SignalReviewItem` を更新）。2026-12-15（ウォッチがない人のホームは灰色の寝顔にせず、見出しと説明で使いどころを言うようにし、`OmamoriPetAvatar`・`HeroStatusCard` を更新）。きろくの「この 7 日」に顔と点の説明を足して `WeekGlanceCard` を更新。「前後のようす」はウォッチの記録を QR コードで取り込む方式をやめて自動で届くようにし、時間軸は記録があるときだけにした。`WatchStatusSurface` から QR の行を外した）。2026-12-15（「ウォッチをつなぐ」画面 `WatchSetupScreen` を足し、`WatchSetupGuideCard` を入口だけの形にした。初回案内を 4 ページにし、見本の部品 `OnboardingHomeMock`・`OnboardingWeekGlanceMock` を廃止した。気持ちの記録に「取り消す」を足し `FeelingQuickRecordRow`・`HeroStatusCard` を更新。ウォッチがない人には設定の通知の操作を出さないようにし `SettingsSwitchRow` に追記）。2026-12-14（監査の指摘：深呼吸の進み具合を `BreathingCycleDots` にそろえ、設定画面のまとまりを整えて `CollapsibleSectionHeader`・`HealthDataItem` を追加した。`HistoryTimelineRow`・`WeekGlanceCard` も同日に更新。深呼吸の時間の色を青磁にそろえ `OmamoriPetAvatar`・`BreathingCycleDots` を更新。ホームの文言の重複を減らし `HeroStatusCard`・`AiReflectionCard` の役割分担を追記。Wear ホームの待機表示・気持ちの出し方・心拍の色を整え、`WatchPetHeader` を登録し `BiometricSummaryPanel` を更新。深呼吸の完了は小さい画面でも 1 画面に収める。アイコンと意味を 1 対 1 にそろえ、`DayReserveCard`・`SignalReviewItem`・`HealthDataItem`・`HistoryTimelineRow`・`OmamoriTopAndNavChrome` の記述を直した。呼び名を `docs/ART_DIRECTION.md` §5「呼び名の表」にそろえて記述を直した。ホームの主役カードを状態と次の一手に絞り、`FeelingRecordCard` を登録して `HeroStatusCard`・`FeelingQuickRecordRow`・`OmamoriPetAvatar`・`OnboardingHomeMock`・案内 3 枚の出し方を更新。日本語の改行の決まりに合わせ、`FeelingQuickRecordRow`・`HealthDataItem`・`SettingsSwitchRow`・`BiometricSummaryPanel` に狭い画面の組み方を追記。ひとことは中身があるときだけ出すようにし、`AiReflectionCard` の出す条件と状態を書き直した。透明度で薄めた文字をなくし、`FeelingQuickRecordRow`・`OnboardingChoiceCard`・ウォッチフェイスの記述を直した。Wear の読ませる情報を押せない部品から出して `WatchStatusSurface` を登録し、ウォッチフェイスの色をテーマの値にそろえた。気持ちの詳細の時間軸の静止の帯を背景と 3:1 以上にして凡例を足し、狭い画面のホームの静止の行を組み直して `HeroStatusCard` に追記。Wear の深呼吸の完了は言葉を 1 回にし、ウォッチフェイスのハートをホームと同じ色にそろえた。大きな文字で主ボタン・曜日・「スキップ」が欠けないようにし、時間軸の目安の破線と時刻の組み方を「前後のようす」に追記）
- 対象コミット：`c4445bc`（設定画面）、`0e6376c`（深呼吸の画面の進み具合）、`763eaba`（深呼吸の時間の色）、`730b93a`（ホームの文言の重複）、`de25e4d`（Wear の待機表示・気持ち・色）、`78f6a00`（アイコンの対応）、`ddf83b1`（ホームの主役カード）、`7b6f0b0`・`4cd36aa`（呼び名と表記）、`e93ebe3`（透明度の文字）、`c3538de`（ひとことの出し方）、`04041de`（静止の帯と静止の行）、`3436b3d`（Wear の完了の言葉とウォッチフェイスのハート）。`master` は `93be8e4` まで取り込み済み
- 実装との照合：`./scripts/check_ui_catalog.sh`（手順は `docs/UI_VERIFICATION.md`）
- アート方針：`docs/ART_DIRECTION.md` の版 `1.25` に準拠

---

## パーツ一覧（役割順に並べる）

| パーツ名 | 役割 | 正本の場所（コード／ファイル） | 状態 |
| --- | --- | --- | --- |
| OmamoriPetAvatar | 4状態の感情・呼吸リズムを伝えるお守りシンボル | `mobile/.../OmamoriPetMobileCanvas.kt` (`OmamoriPetMobileAvatar`) / `wear/.../OmamoriPetWearCanvas.kt` (`OmamoriPetWearAvatar`) | 使用中（双子正本） |
| HeroStatusCard | 今画面の主役（状態・心拍・1分深呼吸への導入） | `mobile/.../ui/screens/HomeMobileScreen.kt` | 使用中 |
| FeelingRecordCard | 主役カードの下で、気持ちの記録を体の状態と分けて置く面 | `mobile/.../ui/screens/HomeMobileScreen.kt` | 使用中（新規） |
| WatchPetHeader | Wear ホームの主役（ペット・気持ちの名前・状態の見出し） | `wear/.../WatchScreens.kt` (`WatchPetHeader`) | 使用中 |
| BiometricSummaryPanel | Wear ホームの非インタラクティブ心拍・静止状態表示 | `wear/.../WatchScreens.kt` (`BiometricSummaryPanel`) | 使用中 |
| WatchStatusSurface | Wear で、操作ではない状況や結果を読ませる面 | `wear/.../WatchScreens.kt` (`WatchStatusSurface`) | 使用中（新規） |
| AiReflectionCard | 端末内AIの言葉か、今日の記録からの短い気づき（中身があるときだけ） | `mobile/.../ui/screens/HomeMobileScreen.kt` | 使用中 |
| HealthConnectRecoveryCard | Health Connect 権限未許可時の復旧導線 | `mobile/.../ui/screens/HomeMobileScreen.kt` | 使用中 |
| WellnessNoticeCard | 医療非該当・自己観察目的の注記カード | `mobile/.../ui/screens/MobileScreenCommon.kt` | 使用中（プライバシー画面のみ） |
| SectionHeader | 一覧・設定画面の統一セクション見出し（押せない） | `mobile/.../ui/screens/MobileScreenCommon.kt` (`SectionHeader`) / `wear/.../WatchScreens.kt` (`ListSubHeader`) | 使用中（統合済み） |
| DemoModeFilterGroup | 動作確認用デモ状態の排他選択（Mobile） | `mobile/.../ui/screens/SettingsSampleScreen.kt` (`DemoModeSelector`) | 使用中 |
| HistoryTimelineRow | 呼吸・気づきイベントのタイムライン行（＋DemoTagBadge） | `mobile/.../ui/screens/HistoryMobileScreen.kt` | 使用中 |
| SettingsSwitchRow | 即時反映される ON/OFF 設定行（行全体トグル対応） | `mobile/.../ui/screens/SettingsMobileScreen.kt`（`ListItem`＋`Switch`＋`toggleable`） / `wear/.../WatchScreens.kt` (`SwitchButton`) | 使用中 |
| AlertAmountChoices | 通知の回数（多め〜かなり少なめ）を言葉で選ぶ | `mobile/.../ui/screens/SettingsMobileScreen.kt` (`AlertAmountChoices`) | 使用中（2026-12-15 新規） |
| SettingsNavigationRow | 設定から別の画面を開く行 | `mobile/.../ui/screens/SettingsMobileScreen.kt` (`SettingsNavigationRow`) | 使用中（2026-12-15 新規） |
| SettingsSubScreen | 設定から開く画面の題・もどる・本文の枠 | `mobile/.../ui/screens/SettingsMobileScreen.kt` (`SettingsSubScreen`) | 使用中（2026-12-15 新規） |
| BreathingCycleDots | 深呼吸が何回目かを示す 5 つの点 | `mobile/.../ui/screens/BreathingMobileScreen.kt` (`BreathingCycleDots`) / `wear/.../WatchScreens.kt` (`WearBreathCycleDots`) | 使用中 |
| OmamoriTopAndNavChrome | モバイルの TopAppBar と画面幅適応型ナビゲーション | `mobile/.../MainActivity.kt`（`CenterAlignedTopAppBar`＋`NavigationBar` / `NavigationRail`） | 使用中 |
| OnboardingWindowDots | 最大5ドットの窓進捗表示（総ページ数を数えさせない） | `mobile/.../ui/screens/OnboardingComponents.kt` | 使用中（新規） |
| OnboardingChoiceCard | 初回オンボーディング用の3択カード（弾み反応付き） | `mobile/.../ui/screens/OnboardingComponents.kt` | 使用中（新規） |
| WatchSetupGuideCard | ウォッチの持ち主で心拍がまだ届かないときの、つなぎ方への入口 | `mobile/.../ui/screens/HomeMobileScreen.kt` | 使用中 |
| WatchPermissionNoticeCard | ウォッチでバックグラウンドの心拍の許可がないことを伝える注意 | `mobile/.../ui/screens/HomeMobileScreen.kt` | 使用中（2026-12-22 新規） |
| WatchPermissionCard | Wear ホームで、センサーや心拍の許可を頼むカード | `wear/.../ui/WatchScreens.kt` | 使用中（2026-12-22 に共通化） |
| WatchSetupScreen | ウォッチの状況を見分けて次の一手を出す 3 手順（「ウォッチをつなぐ」画面） | `mobile/.../ui/screens/WatchSetupScreen.kt` | 使用中（新規） |
| FeelingQuickRecordRow | 「ホーム」の `FeelingRecordCard` に常設する、気持ちを 1 タップで記録する顔の列 | `mobile/.../FeelingRecordUi.kt` | 使用中（2026-12-11 新規） |
| WeekGlanceCard | 「きろく」上部の「この 7 日」俯瞰（曜日ごとの気持ちの顔と深呼吸の葉、回数 2 つ） | `mobile/.../HistoryMobileScreen.kt` | 使用中（2026-12-11 新規） |
| DayReserveCard | 今日の余裕が少ない日・体の変化かもしれない日だけ出す控えめな 1 枚 | `mobile/.../ui/screens/DayReserveCard.kt` | 使用中 |
| SignalReviewItem | 体のサインが本人の気持ちの記録と合っているかの答え合わせ行 | `mobile/.../ui/screens/SettingsHealthScreen.kt` | 使用中 |
| HealthDataItem | 健康データの読み取りをまとめて許可し、状況を文で示す行 | `mobile/.../ui/screens/SettingsHealthScreen.kt` (`HealthDataItem`) | 使用中（2026-12-14 新規） |

> **オンボーディング図版に関する注記**：初回案内の「使い方は 3 つだけ」の 3 行と最後の試し呼吸は画面固有の構成で、他画面で流用するパーツではないためカタログ単体登録は行わない（`OmamoriPetMobileAvatar`、`pet_*` の静止画、既存の M3 アイコンのみ流用）。

---

## パーツ詳細

### OmamoriPetAvatar
- 役割：お守りペットの現在の状態（平静・静止上昇・呼吸中・待機）と呼吸テンポを、言葉の前に直感で伝える。
- 使う場面：Mobile 今画面・呼吸画面、Wear ホーム・呼吸画面・完了画面。
- 使わない場面：設定画面、履歴行、エラー説明カードなどの管理 UI。
- 状態：4状態（CALM / ELEVATED_AT_REST / BREATHING / RESTING）／ タップ反応（ウインク＋体の伸縮）／ 深呼吸完了のよろこび（`celebrateTrigger`）／ 動き軽減モード（静止ポーズ）。
- 体の色：ふだんは心拍の色（`PetBodyTone`）。深呼吸の時間（`inBreathingSession`。既定は呼吸中の表情のとき、深呼吸の画面は完了まで true）は `secondary` の青磁にそろえ、心拍高めの輪も出さない。色の切り替えは `OmamoriMotion`（Wear は `motionScheme`）の効果用の動きで、動き軽減モードでは即時。タイル・コンプリケーションの呼吸中の静止画は青磁の 1 枚（`pet_breathing`）。
- 動きの一覧（アート方針 1.8、正本は `PetMotion.kt` の `PetEyeScripts` / `PetBodyScripts`）：
  - 待機（おだやか）：約 4 秒周期（Wear は保持時間を 1.4 倍にするため約 5.7 秒）で体がわずかに上下（1.6%）し、視線に合わせて 2〜3° 傾く（傾きの入り切りも補間し、タップの揺れと合わせて 4° 以内）。まばたきは 2〜5 秒の不規則な間隔で、4 回に 1 回ほど 2 回続ける。
  - タップ：横に潰れて縦に伸びる 1 往復（8%、260ms）＋片目ウインク＋オーラが一瞬広がる。1.5 秒以内の連続タップは 2〜3 回目が左右に揺れ（4°）、4 回目以降は小さくうなずくだけでウインクもしない。
  - 深呼吸中：現行の膨縮に加え、吸うと体が持ち上がり吐くと沈む（合計 1%）。
  - 深呼吸完了：2 回はねて（ばねの行き過ぎを含めて 6% 以内）笑顔の目（細めて外側を持ち上げる。形は角丸四角のまま）になり、オーラが 1 度広がって 1.2 秒で収まる。Mobile `BreathingMobileScreen` と Wear `BreathingWatchScreen` の完了時に `celebrateTrigger` で起こす（深呼吸中に届いた反応は消費せず、明けてから再生する。Wear は完了画面に入るたびに 1 回）。
  - 心拍が少し高め（黄）：ときどき小さく震える（1%）。高め以上（赤・紫）：輪はそのまま、体がゆっくり縮こまる（2%）。
  - 気持ち：不安は視線が泳ぎ体が縮む（2%）、落ち込みはゆっくり沈む（3%）、イライラは短く小刻みに揺れて止まる（2°、1 回）、いい感じはわずかに上下する。
  - 待機中（データ欠損・眠り）：眠そうな目でゆっくり上下（1%）。ウォッチがあるのにデータがないときだけの姿で、ウォッチがない人のスマホは緑のおだやかの顔にする（`MobileUiState.isWithoutWatch`）。
  - 動き軽減モード：体は静止。タップでウインク、完了で笑顔の目だけを即時に切り替える（このためタップ操作は動き軽減モードでも有効。連続タップでもウインクは必ず返す）。
  - 外周オーラと心拍高めの輪は体が動いても中心に留まり、体と目だけが移動・傾き・伸縮する。Wear は電池のため保持時間を `WEAR_DWELL_SCALE` 倍に伸ばす。
- 狙い：数値を読む前に「今の自分は大丈夫か／息を整えるときか」を柔らかい表情と色で一瞬で感じてもらう。
- アート方針との対応：「世界の言葉」「形の言語（ミニマル球体＋丸四角目）」「動きの性格」に準拠。
- バリエーション：サイズ（Mobile Hero `152dp`（2026-12-14 に中央配置へ変えて 128dp から拡大） / 呼吸 `160dp` / 設定の表情プレビュー `48dp`（2 列。状態名が語の途中で割れる幅では 1 列。Wear のプレビューも同じ） / オンボーディング `56〜152dp`、Wear ホーム `48dp` / 呼吸 `70dp`（高さ 225dp 未満の画面は `52dp`） / 完了 `54dp`（同 `48dp`））。
- 実装の場所：`mobile/.../ui/components/OmamoriPetMobileCanvas.kt`、`wear/.../ui/OmamoriPetWearCanvas.kt`
- 体験デモでは、共通のベクター素材（`shared/src/main/android-res/drawable`）で、おだやか・淡い黄色・淡い赤・淡い紫の4つの表情を順に表示する。
- スマホとWear OSのホームは、静止中の心拍が高めの判定を満たしたときに心拍差に応じて同じ色付き表情を描く。ウォッチで選んだ色をスマホへ同期し、タイルとウォッチフェイスでも反映する。
- スマホの「ホーム」は、本人が選んだ気持ちを端末内に保存して「きろく」に並べる。記録から3分間は、スマホとWear OSのホームに同じ青い表情と感情名を表示する。ウォッチへは表示中の気持ちと記録時刻を同期する。
- 登録日と経緯：2026-11-17 既存資産の棚卸しにより登録。当初は `:shared` が純 JVM のため双子正本として同期管理していたが、2026-12-11 に目の姿勢・待ち時間・固有色を `shared/.../model/PetMotion.kt`（`PetEyeScripts` / `PetBreathingEye` / `PetPalette`）へ統合し、Mobile と Wear は描画だけを持つ構成にした。Wear は `WEAR_DWELL_SCALE` でまばたき以外の保持時間を伸ばす。2026-12-11（PR-D）に体の動き `PetBodyScripts` と一度きりの反応 `PetReaction` を追加。

### HeroStatusCard
- 役割：Mobile「ホーム」画面の唯一の主役として、ペットと今の状態、数値、次の一手（深呼吸）だけを中央 1 列に置く。
- 使う場面：`HomeMobileScreen` の最上位（Expanded 画面では左ペイン）。
- 使わない場面：履歴画面・設定画面など他画面への使い回し。気持ちの記録は載せない（`FeelingRecordCard`）。
- 大きな文字：主ボタンと「スマホで開く」は行数を制限せず切らない。文字が 1.5 倍を超えるときは主ボタンの左右の余白を 32dp から 16dp に詰めて 1 行に収める（2 行の大きな面はペットより重く見えるため）。それでも入らないときは中央寄せで折り返し、日本語は「1分間の／深呼吸」の位置で分ける。
- 並び：（同期・デモの行。同期かデモがあるときだけ）→ ペット（記録直後は表情だけが変わる。感情名は `FeelingRecordCard` に出す）→ 状態の見出し → 「心拍 80 bpm」の数値 → じっとの状況といつもの心拍の行 → 説明の 1 文 → 主ボタン → ウォッチで開く。
- 状態：コンテナ色は 2 通り（データがない・待機中の表情は `surfaceContainerHigh`、それ以外は `primaryContainer`）で、切り替わりは穏やかに遷移する。ウォッチなし・ウォッチ未同期・同期済み・デモ表示。ウォッチなし（一度も受け取らず接続もなく、デモでもない）は `primaryContainer` で、ペットは起きたおだやかの顔。
- 心拍の数値：前に「心拍」を添える。いつもとの差（+18 など）は状態の見出しが言うので出さない。`FlowRow` で、大きな文字の狭い画面では「心拍」と数値の 2 行にする（数値と単位は離さない）。
- じっとの状況といつもの心拍の行（「3分以上じっと · いつもは 62 bpm」）：心拍の数値があるときだけ出す（未装着・未着信では出さない）。心拍が届く前に Health Connect の安静時心拍があるときは「いつもの心拍 62 bpm」の 1 行（`baseline_hc_only`。ウォッチなしでは、見出しと説明の間を空けないように説明の下に置く）。アイコンと状況を 1 つの項目、いつもの心拍を次の項目にした `FlowRow` で、狭い画面の大きな文字では「·」の後ろで 2 行になる（アイコンは 1 行目の文と離れず、行は中央にそろう）。読み上げは 1 つにまとめる。
- 次の一手：ふだんは塗りの主ボタン「1分間の深呼吸」を 1 つ（幅は文字なり。ペットより重くしない）。ウォッチで開くは、ウォッチとつながっていて、デモでなく、装着中か未同期のときに主ボタンのすぐ下に出す。手首で呼吸中は塗りボタンとウォッチで開くを出さず、「スマホで開く」の `TextButton` だけにする。
- 表示名：心拍の色に合わせて「心拍が少し高め／心拍が高め／心拍がかなり高め／心拍がとても高め」を使い、スマホ・ウォッチ・タイル・ウォッチフェイス・表情プレビューで共通リソースを参照する。
- 狙い：開いて 3 秒で、ペットと今の状態が目に入り、「今はこれだけで大丈夫」と感じられるようにする（仮説）。
- アート方針との対応：ElevatedCard を主役 1 枚に限定し、状態ごとに穏やかな色遷移を適用。主ボタン（`Button`）＋副導線（`TextButton`）の強弱を徹底。
- 文言の役割分担：同じ語・数値・提案は 1 回だけ出す。見出し＝状態（ウォッチの心拍待ちは「待機中」。ウォッチなしは状態がないので、使いどころ「落ち着かないときに」とし、説明「ペットと一緒に、呼吸を整えます。」とひと続きで読ませる）、数値＝心拍と差だけ、説明＝状況か気持ち（数値や提案は書かない。おだやか・深呼吸中は出さない）、主ボタン＝行動。「1分」「深呼吸」の導入は主ボタンに任せ、初回ヒントは置かない。
- バリエーション：CTA は `primary`。
- 実装の場所：`mobile/.../ui/screens/HomeMobileScreen.kt` (`HeroStatusCard`)
- 登録日と経緯：2026-11-17 棚卸し・3問テストにより「動作状態ピル枠の廃止」「副ボタンの TextButton 化」を実施して登録。2026-12-11（PR-B）：ペットを 92dp → 128dp に拡大し、気持ちの記録を `FeelingQuickRecordRow` に置き換えた。2026-12-14（監査の指摘）：1 枚に 7 段が重なっていたため、気持ちの記録を `FeelingRecordCard` に分け、ペットを中央で 152dp にし、主ボタンを文字幅にした。

### FeelingRecordCard
- 役割：気持ちの記録を、体の状態（実測の色の面）と分けた中立の面に置く。
- 使う場面：`HomeMobileScreen` の `HeroStatusCard` のすぐ下（Expanded 画面では左ペイン）。常設。
- 使わない場面：他の画面、ほかの補助情報の置き場所（中身は `FeelingQuickRecordRow` だけ）。
- 状態：`FeelingQuickRecordRow` に従う。
- 狙い：自己申告の気持ち（青の世界）と実測の体の状態を混ぜず、主役カードの段を減らす。1 タップで残せる近さは保つ。
- 統一を崩さない理由：既存の Filled `Card`（`surfaceContainerLow` + `shapes.large`）と顔の列を組むだけで、新しい色や形を足さない。
- アート方針との対応：§3 気持ちの記録時の表情（中立の面に青い顔）。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/HomeMobileScreen.kt` (`FeelingRecordCard`)
- 登録日と経緯：2026-12-14 監査の指摘で新設。主役カード内の区切り線で分ける案は、体の色の面に気持ちが残るため採らなかった。

### FeelingQuickRecordRow
- 役割：いまの気持ち（いい感じ・不安・落ち込み・イライラ）をダイアログなしで 1 タップで記録する。
- 使う場面：`FeelingRecordCard` の中（常設）。
- 使わない場面：きろく・設定・呼吸画面。
- 状態：通常／保存中（連打抑止）／直近 3 分以内に記録した気持ち（顔の後ろに淡い丸、名前の代わりにチェック。下に「「不安」を記録しました」と「取り消す」の `TextButton`。大きな文字では「取り消す」が次の行に回る。TalkBack の名前は保ち「記録中」を伝え、記録の文は読み上げで知らせる。チェックの付いた顔を続けて押しても記録は増えない）／保存・取り消しの失敗（1 行の案内）。保存できたときだけ OS 標準の確認触覚。
- 見出しは「いまの気持ちを残す」（行為名。疑問文にすると開くたびの問いかけになり圧が出るため避ける）。TalkBack の操作ラベルは「記録する」。
- 狙い：記録のたびにダイアログを開かせず、「選ぶだけ」で済ませる。顔は `pet_feeling_*` の静止画で、ホームのペット（動くアバター）と役割を分ける。
- アート方針との対応：顔の名前は置く面の `contentColor`、見出しは補助の `onSurfaceVariant`（透明度で薄めない）。塗りボタンを増やさない。顔の押せる範囲は 64dp 以上。
- バリエーション：顔は 4 列。名前の幅が入らない大きな文字の狭い画面では 2 列×2 行（選択肢は `Feeling` enum に従う。2026-12-11 PR-C で先頭に「いい感じ（GOOD）」を追加。良い日も残せるようにし、状態名「おだやか」と区別するため文言は「いい感じ」）。
- 実装の場所：`mobile/.../ui/screens/FeelingRecordUi.kt` (`FeelingQuickRecordRow`)
- 登録日と経緯：2026-12-11 PR-B で `FeelingRecordDialog` を廃止して新設。2026-12-14 記録直後の名前の重複をなくした。

### WatchPetHeader
- 役割：Wear ホームの主役。ペット、状態の見出し（「おだやか」「心拍が高め」「待機中」など）を縦に並べ、スマホで気持ちを記録した直後の 3 分だけ、ペットの下に気持ちの名前を添える。
- 使う場面：`HomeWatchScreen` の先頭。
- 使わない場面：呼吸・完了・設定の画面。
- 状態：状態の見出し（見本の表示中は、いちばん上の同期の行に「見本を表示中」を出す）／気持ちあり（見出しは残し、名前は見出しより小さく `onSurfaceVariant`。ペットは目だけが気持ちに従い、体の色は心拍のまま）。TalkBack は気持ちの名前を追加の読み上げで知らせる。
- 狙い：スマホの「ホーム」と同じく、実測の状態と自己申告の気持ちを別のものとして同時に読めるようにする。
- アート方針との対応：§3「気持ちを記録したときの表情」。見出しが主役で、気持ちの名前は従属させる。
- バリエーション：なし。
- 実装の場所：`wear/.../ui/WatchScreens.kt` (`WatchPetHeader`)
- 登録日と経緯：2026-12-14 の監査で、Wear だけ気持ちの名前が状態の見出しに置き換わっていたため、スマホと同じ形にして登録。

### BiometricSummaryPanel
- 役割：Wear OS ホーム画面で現在の心拍・動作判定・平常時目安を誤タップなしで読ませる。
- 使う場面：`HomeWatchScreen` の `TransformingLazyColumn` 内。
- 使わない場面：タップ操作が必要な設定やボタン。心拍が届くのを待つ間（見出しの「待機中」が伝えるので枠ごと出さない）。
- 状態：実測あり（数値は `onSurface`、ハートは `onSurfaceVariant`）／未装着（「未装着」の 1 行）。状態の色は数値に使わず、ペットの体と見出しが伝える（スマホの主役カードと同じ）。
- 狙い：誤って押して呼吸画面に飛ばさず、実測根拠だけを静かに伝える。
- アート方針との対応：Wear M3 `SurfaceTransformation` + `transformedHeight` 準拠、`ic_favorite_rounded` と `tnum` 統一。面は `WatchStatusSurface`。§5 の改行の決まり。
- バリエーション：心拍の行が 1 行に入らないとき（小さい画面の大きな文字）は、飾りのハートを外して数値を優先する（`HeartRateLine`）。
- 実装の場所：`wear/.../ui/WatchScreens.kt` (`HomeWatchScreen` 内 `biometric_panel`)
- 登録日と経緯：2026-11-17 既存の手書き背景から Wear M3 `SurfaceTransformation` ベースへ統一して登録。2026-12-14 の監査対応で、心拍待ちの「計測を待っています」を外し、数値の色をミント（`primary`）から `onSurface` にした。

### WatchStatusSurface
- 役割：Wear の一覧で、押すものではない状況や結果（目安の計測中など）を読ませる面。
- 使う場面：`HomeWatchScreen` と `DemoSettingsWatchScreen` の目安の計測中（`CalibrationProgressPanel`）、`BiometricSummaryPanel` の土台。
- 使わない場面：押すと何かが起きるもの（`Button`・`Card` を使う）。1 行で足りる状況は面を持たない文にする（1 時間休止した後の「休止しました」、目安を測れない理由）。
- 状態：一覧の端で縮む形（`SurfaceTransformation` を渡す）と、渡さない形。色は中立の `surfaceContainer`、計測中は `secondaryContainer`。
- 狙い：読ませる文が無効の薄さ（約 2.9:1）にならず、読み上げでも「無効なボタン」にならないこと。
- 統一を崩さない理由：`BiometricSummaryPanel` で使っていた面を分けただけで、新しい色や形を足さない。
- アート方針との対応：§3「読ませる情報は押せない部品に入れない」、§4 の「面で分ける」。
- バリエーション：押せない部品を残すのは、いまは押せない操作そのものを示す所だけ（目安を測れないときの「目安を測る」、保存中の「振り返り用の計測」のスイッチ）。
- 実装の場所：`wear/.../ui/WatchScreens.kt` (`WatchStatusSurface`)
- 登録日と経緯：2026-12-14 監査の最終確認で、無効のボタンやカードに状況の文を出していたため、面を分けて登録した。2026-12-15 に記録の前後の計測の一覧（QR コード）をなくし、使う場面から外した。

### AiReflectionCard
- 役割：端末内AIの短い言葉か、今日の記録からの気づきを届ける。状態・心拍の数値・深呼吸への導入は `HeroStatusCard` の役割なので繰り返さない（深呼吸中だけは、いまの呼吸のこつを添える）。端末AIの文が数値・心拍・深呼吸の提案（おだやかのときは状態名も）を含むときは、定型文に差し替える（`repeatsHeroCard`）。
- 使う場面：`HomeMobileScreen` の Hero 下（Expanded 画面では右ペイン）。出すのは文があるときだけで、端末AIの言葉、今日の深呼吸の記録からの定型文、深呼吸中の呼吸のこつの 3 つ。
- 使わない場面：Wear 画面・呼吸中画面（呼吸中の認知負荷を避ける）。伝える中身がないとき（定型文が空を返す：端末AIが使えないか作れず、今日の記録もない）。端末AIの準備中・準備の失敗・最初の生成待ちは、それだけではカードを出さない（準備の状況は設定の「ひとことの言葉づくり」が伝える）。
- 状態：
  - 非表示（文がない）。
  - 定型（見出しと本文。更新ボタンなし）。
  - 端末AIが使える（見出しの右に更新ボタン。条件は `canRegenerateAdvice`：端末AIが使えて、歩いた直後でない。定型文は同じ入力で同じ文になるため出さない）。
  - 更新中（前の文を残し、ボタンの中の印だけが回る。ボタンは無効で、読み上げ名は変えず状態に「新しくしています」を持つ。高さは変わらない）。利用者が押した後の新しい文は読み上げでも知らせ、作れなかったときは前の文を残す。
- 狙い：主役と同じことを言い直さず、「そばで見てくれている」と感じられる別の角度を足す。言うことがないときは黙り、Hero より主張させない。
- アート方針との対応：§5「補助は中身があるときだけ」。シャドウなし Filled `Card`（`surfaceContainerLow`）＋ `animateContentSize`。後から届いた文は静かに広がって現れる（動きを減らす設定では即時）。更新はヘッダー右端の `IconButton` のみ。
- バリエーション：なし。広い画面で右ペインに出すものがないときは、2 ペインにせず主役を中央に置く。
- 実装の場所：`mobile/.../ui/screens/HomeMobileScreen.kt` (`AiReflectionCard`, `AdviceRefreshButton`, `AdviceBody`, `splitAdviceForDisplay`)
- 登録日と経緯：2026-11-17 棚卸し・情報削減監査によりフッター行（テキストボタン・出典常時注記・準備導線）を削減・移設して登録。2026-12-11（PR-B）：本文は既定で先頭 1 文だけを表示し、続きがあるときだけ「もっと読む」で開く（和文 40 字・欧文 80 字以内はそのまま）。テンプレート文言を 40 字以内に短縮し、Gemini Nano のプロンプトも「1 文・40 字以内」に変更。2026-12-14（監査の指摘）：主役カードと同じ提案・数値を繰り返さないよう、定型文を今日の深呼吸の記録にもとづくものにし、端末AIには心拍の数値を渡さない。同日、中身が空でもカードが出て、端末AIがない端末で同じ「そばにいます。」が続き更新も効かなかったため、上の出し方にした。

### HealthConnectRecoveryCard
- 役割：Health Connect 権限が未許可・要対応のときだけ、静かな復旧導線を出す。
- 使う場面：`HomeMobileScreen`（未許可時のみ条件表示）。状況の案内は一度に 1 枚で、`DayReserveCard`・`WatchSetupGuideCard` が出るときは譲る。
- 使わない場面：連携済み・非対応端末時（設定タブ側へ任せる）。
- 状態：安静時心拍が未許可、または睡眠をまだ尋ねていない（表示）／両方許可済み・睡眠を選ばなかった（非表示）。「許可する」は設定の「睡眠や心拍の読み取り」と同じ項目をまとめて求める。
- 狙い：必要なときだけ迷わず許可へ進めるようにし、日常の画面を塞がない。
- アート方針との対応：`OutlinedCard` + `TextButton` 2 つ（許可／あとで）。塗りボタンを使わず主役の主ボタンと競合させない。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/HomeMobileScreen.kt` (`HealthConnectRecoveryCard`)
- 登録日と経緯：2026-11-17 棚卸しにより登録。2026-12-11（PR-B）：`FilledTonalButton` を `TextButton` に下げ、「あとで」を初回から常に出す（押すと以後はホームに出さず設定のみ）。2026-12-22：安静時心拍だけを求めていて、許可しても睡眠スコアが出なかったため、睡眠もまとめて求め、見出しを設定と同じ「睡眠や心拍の読み取り」にした。

### WellnessNoticeCard
- 役割：医療機器ではないことを落ち着いたトーンで共通表示する。
- 使う場面：`PrivacyRationaleActivity` 最下部だけ。
- 使わない場面：ホーム画面・呼吸画面（日常の静けさを邪魔しない）。設定画面の最下部はカードではなく、短い 1 文（`settings_disclaimer_short`）を置く。
- 状態：静的表示のみ。
- 狙い：安心感と法的な明確さを同じ見た目で統一して伝える。
- アート方針との対応：補助注記向けの `OutlinedCard`（`shapes.medium` + `onSurfaceVariant`）。
- バリエーション：外部からの `Modifier`（余白・幅）のみ許可。
- 実装の場所：`mobile/.../ui/screens/MobileScreenCommon.kt` (`internal fun WellnessNoticeCard`)
- 登録日と経緯：2026-11-17 `SettingsMobileScreen` と `PrivacyRationaleActivity` に重複していた `OutlinedCard` を統合。その後、設定の最下部は短い 1 文に置き換わり、カードはプライバシー画面だけで使う（2026-12-13 に実装と照合して記載を直した）。

### SectionHeader
- 役割：リストや設定内のグループ境界とセクション名を統一リズムで示す。
- 使う場面：`HistoryMobileScreen`（今日／それ以前）、`SettingsMobileScreen`（通知・深呼吸・データ・使い方）。Wear では `ListSubHeader` を正本とする。
- 使わない場面：カード内部の小見出し。押して開くまとまり（見出しは押せないものだけにする。開く操作は行にする）。
- 状態：静的表示（`semantics { heading() }` 付き）のみ。
- 狙い：一覧のスキャン性を高め、画面間で同じ視覚リズムを保つ。緑の文字を見出しだけにして、押せる行と見分けられるようにする。
- アート方針との対応：`titleSmall` + `primary`、統一パディング（16dp 横、上 16dp、下 4dp）。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/MobileScreenCommon.kt` (`SectionHeader`)
- 登録日と経緯：2026-11-17 `DemoModeSelector` 内の独自見出しと履歴セクション見出しを統合して登録。2026-12-14 に開閉型を加えた。2026-12-15 苦手な人の目線のレビューで、同じ緑の文字なのに押せる見出しと押せない見出しが混じると指摘され、開閉型をやめた。

### DemoModeFilterGroup
- 役割：検証・デモ用の4状態（実測／おだやか／静止中に高め／歩いた直後）を切り替える。
- 使う場面：`SettingsSampleScreen`（設定の「見本の画面を試す」）。先に「本当の心拍ではありません」と書き、直前に「「ホーム」に表示する状態」のラベル（見出しの意味を持つ）を置く。見本を選ぶと、下に「「ホーム」で見る」の主ボタンを出す。
- 使わない場面：ホーム画面と設定の最初の画面（誤ってデモに切替えないように隔離）。
- 状態：選択中（チェックアイコン＋塗り）／非選択。
- 狙い：狭い画面・文字拡大・日英切替でも文字が切れず安全に切り替えられる。
- アート方針との対応：`FlowRow` + `FilterChip` による非色伝達（チェックアイコン併用）。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/SettingsSampleScreen.kt` (`DemoModeSelector`)
- 登録日と経緯：2026-11-17 `SingleChoiceSegmentedButtonRow` の文字切れ懸念解消のため変更・登録。2026-12-15 設定の最初の画面から別の画面に移した（偽の高い心拍が使い方と同じ場所に出て怖い、という指摘）。

### WeekGlanceCard
- 役割：直近 7 日（今日を含む）の自分の状態を「流れ」として眺める。曜日ごとに記録した気持ちの顔（最新 1 つ。ほかの記録は下の一覧で見る）と深呼吸の葉、下に顔と点の意味（「残した気持ち」「気持ちの記録なし」）、「🌱深呼吸N回（今日n回）」と「心拍が高めの通知K回」。回数の行の葉が、日の下の葉の凡例を兼ねる（文字は絵文字ではなく同じアイコン）。顔と点の説明は出ている印の分だけ出し、読み上げは日ごとの内容（気持ちの名前・記録なし）で伝わるので対象にしない。
- 使う場面：`HistoryMobileScreen` の最上部（記録が 1 件でもあるとき）。
- 使わない場面：「ホーム」（主役カードと競合させない）、記録詳細。
- 状態：7 日に記録あり／7 日に記録なし（「この 7 日の記録はまだありません」）／見本の記録のみ（「見本の記録 · n 回」を小さく添える）。
- 狙い：点数や判定を出さず、自分で読み取れる最小限の材料（いつ・どんな気持ち・深呼吸したか）だけを並べる。
- アート方針との対応：「数値が詰め込まれたダッシュボードはやらない」に従い、数字は 2〜3 個まで。Filled Card（`surfaceContainerLow` + `shapes.large`、内側 16dp・間隔 12dp。ほかの補助カードと同じ形）。TalkBack には曜日ごとの内容を 1 つにまとめて読み上げる（曜日は省略せず、今日を示し、日の区切りで間を取る）。
- バリエーション：曜日の短い表記（Mon）が欄に入らない大きな文字の狭い画面では、7 日とも 1 文字の表記（M）にする（`fittingWeekdayLabels`。読み上げは省略しない曜日のまま）。
- 実装の場所：`mobile/.../ui/screens/HistoryMobileScreen.kt` (`WeekGlanceCard`, `buildWeekGlance`)
- 登録日と経緯：2026-12-11 PR-C で「きょうの深呼吸 · N 回」カードを置き換えて新設。2026-12-14 に「+n」を外し（意味が読み取れない）、回数の行に葉を付けて凡例を兼ね、余白と形をほかの補助カードにそろえた。2026-12-15 に灰色の点の意味が分からないという指摘を受けて、顔と点の説明を足した。

### DayReserveCard
- 役割：今日の余裕が少ないかもしれない日や、体調の変化かもしれない日だけ、ホームに控えめに知らせる。不調とは言わない。
- 使う場面：`HomeMobileScreen` で `dayReserve.isNoteworthy` のときだけ（`FeelingRecordCard` の下。Expanded 画面では右ペインの先頭）。状況の案内は一度に 1 枚で、この札が最優先。
- 使わない場面：ふだんの日、呼吸画面、Wear。
- 状態：見出しは「今日はゆっくりめがよさそう」か「体に変化があるかもしれない日」。ウォッチの通知が届くときだけ、通知の早まりを 1 行添える。閉じ（既定）／開く（当てはまった理由と、診断ではない旨の 1 文）。TalkBack には開閉の状態を伝える。
- 狙い：体のサインを日常の邪魔にせず、知りたい人だけが理由を開ける。
- アート方針との対応：シャドウなし Filled `Card`（`surfaceContainerLow` + `shapes.large`）、波のアイコン（`ic_waves_rounded`＝体調の波。葉は深呼吸だけに使う）。行は 56dp 以上。開閉は動き軽減モードで即時。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/DayReserveCard.kt` (`DayReserveCard`)。表示の判定は `:shared` の `DayReserve`。
- 登録日と経緯：2026-12-13 監査でカタログ未登録と分かり登録（実装は PR #34〜#37）。

### SignalReviewItem
- 役割：睡眠・安静時心拍・心拍の間隔のサインが、本人の「よくない気持ち」の記録とどれだけ重なったかを、外したものも含めて見せる。
- 使う場面：`SettingsHealthScreen`（設定の「健康データ」。Health Connect が使えて、答え合わせの結果があるときだけ）。
- 使わない場面：ホーム画面（日常の画面に判定を出さない）。
- 状態：サインごとに「重なっている／はっきりしない／重なっていない／まだ日数が足りない・差が少ない／いい感じの日もそうでない日も記録すると比べられる（記録した気持ちが片方に偏っている）」。
- 狙い：アプリが気づきに使うサインを、本人が確かめられる形で正直に示す。
- アート方針との対応：標準の `ListItem`（アイコン `ic_fact_check_rounded`＋説明）。数値を大きく見せず、言葉で示す。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/SettingsHealthScreen.kt` (`SignalReviewItem`)
- 登録日と経緯：2026-12-13 監査でカタログ未登録と分かり登録（実装は PR #34〜#37）。

### HealthDataItem
- 役割：睡眠・心拍などの Health Connect の読み取りを、まとめて許可する行。許可の状況は件数の記号ではなく文で伝える。
- 使う場面：`SettingsHealthScreen`（設定の「健康データ」）の先頭。
- 使わない場面：ホーム（未許可の復旧は `HealthConnectRecoveryCard`）。月経の記録はとくに個人的なため、この行にまとめず別の行で許可する。
- 状態：未許可／一部だけ許可／許可済み（いつもの心拍が分かれば添える）／拒否が続くと「設定を開く」／Health Connect の更新が必要／使えない端末（ボタンなし）。
- 狙い：並んだ「許可」ボタンのどれを押すかで迷わせない。どのデータを読ませるかは、OS の許可画面で一つずつ選べる。
- アート方針との対応：標準の `ListItem`（アイコン `ic_health_and_safety_rounded`。月経の記録の行は `ic_water_drop_rounded`）＋ `FilledTonalButton`（緑の文字だけのボタンは見出しと紛れるので使わない）。数値を前に出さず、言葉で示す。
- バリエーション：操作ボタンは行の右。大きな文字の狭い画面では本文の下（`ActionListItem`。月経の記録の行と、ひとことの言葉づくりの行も同じ）。ひとことの言葉づくりの行は、端末AIが使えない端末では出さない。準備できるときだけ「準備する」を出し、使えるときは状態の文だけにする（「生成を試す」は 2026-12-15 に廃止）。
- 実装の場所：`mobile/.../ui/screens/SettingsHealthScreen.kt` (`HealthDataItem`)、権限の集合は `mobile/.../health/HealthConnectManager.kt` (`healthDataPermissions`)
- 登録日と経緯：2026-12-14 設定の「許可」ボタン 4 つを、この行と月経の記録の行に整理して登録。

### HistoryTimelineRow
- 役割：深呼吸、心拍が高めの通知、通知の休止の記録を 1 行で表示する。見出しは記録の種類（深呼吸・心拍が高めの通知・通知を1時間休止・気持ちの名前）、補足は「時刻」に数値があれば「 · 数値」を後ろに添える 1 つの型にする（心拍の前後、60 秒でない長さ、心拍の上がり幅といつもの心拍）。
- 使う場面：`HistoryMobileScreen` の `LazyColumn` 内。
- 使わない場面：他画面。
- 状態：通常／見本の記録（`DemoTagBadge`「見本」付き）／アニメーション挿入・削除。
- 狙い：カードで囲みすぎず、アイコンの種類（`Spa`＝深呼吸／`Favorite`＝心拍が高めの通知／`NotificationsPaused`＝通知の休止）と時系列で振り返りやすくする。行頭は顔（36dp）もアイコン（24dp）も同じ 36dp の枠に置き、見出しの開始位置をそろえる。数値は見出しに出さない。
- アート方針との対応：M3 `ListItem` + `HorizontalDivider`（末尾を除く）、デモタグは控えめな `labelSmall` バッジ。
- バリエーション：Breath / Event（Snoozed vs Elevated）/ 気持ち（「前後のようす」を開く）。
- 実装の場所：`mobile/.../ui/screens/HistoryMobileScreen.kt` (`HistoryTimelineRow`, `DemoTagBadge`)
- 登録日と経緯：2026-11-17 タイムライン描画の重複整理として登録。2026-12-14 に行頭の枠をそろえ、深呼吸の 2 通りの表記と数値入りの見出しを「種類＋時刻 · 数値」の 1 型にした。

### 気持ちの記録の「前後のようす」

- 気持ちと記録時刻を先に置き、心拍の1分中央値・静止の状況・深呼吸を、記録の前30分から後15分までの時間軸で見る。実測のない時間は空白にし、「1分ごとの値を見る」でも確認できる。
- 時間軸と凡例は、ウォッチの記録があるときだけ出す。ないときは深呼吸の時刻と秒数の行だけにする（深呼吸だけの時間軸は線 1 本と短い棒になり、壊れて見えた）。
- 時間軸の下の帯：静止は `outline` の低い帯（3dp）、動きは `tertiary` の高い帯（6dp）、未装着は `outlineVariant`。静止と動きは背景と 3:1 以上にし、色に加えて高さでも分けて、凡例も同じ形にする（凡例は入りきらなければ折り返す）。未装着は心拍の点と線がないことと 1 分ごとの値で伝わるため、3:1 の対象にしていない。
- いつもの心拍の線：安静時の値は、計測がある時間軸に `outline` の破線（6dp・間隔 4dp、背景と 4:1）で引き、凡例に破線の「いつもの心拍」を足す。帯とは位置と形（破線）で見分ける。
- 時間軸の時刻：開始と終了は両端、「記録」は記録の時刻の線の下。大きな文字で時刻が持ち場に入らないときは、「記録」の段と両端の段に分ける。時刻は `formatUnbroken` で結び、途中で割らない。
- スマホの設定で許可したHealth Connectの観測を自動で添える。前夜の睡眠と、直前5分・30分の歩数と平均心拍。普段の値は過去14日の同時刻までの区間の中央値で、3日以上の観測がある場合に差を表示する。読み取った観測は端末内に保存する。2026-12-11（PR-C）から、観測は「そのときのデータ」1 枚の折りたたみカードにまとめ、既定では見出しだけを出す（気持ちと前後 45 分の流れを主役にするため）。
- 対応端末では記録時の気圧を計測し、折りたたみ内に表示する。月経記録は個別に許可した場合に、Health Connectの最終開始日から数えた日数を表示する。月齢は根拠の薄い相関を誘うため 2026-12-11 に廃止。
- 事前にウォッチの「設定」で「振り返り用の計測」を有効にする。記録の15分後に集計が締め切られ、Wear OS Data Layer でスマホへ自動で届いて同じ時刻の記録に添う（ウォッチが眠っていると遅れることがあるため、画面では「15分ほど」と書く）（2026-12-15 に QR コードの取り込みから変更）。まだ届いていない 24 時間以内の記録には、ウォッチがある人にだけ出し方を 1 行添える（スマホからはウォッチの入り切りが分からないため、オンの人にも届くまで出る）。ウォッチ内の一時データと送り待ちは設定をオフにすると削除され、届いたデータはスマホの各記録から削除できる。
- 実装の場所：`mobile/.../ui/screens/FeelingDetailScreen.kt` と `wear/.../ui/FeelingContextWatchScreen.kt`（入り切りと説明の文だけ）。

### SettingsSwitchRow
- 役割：即時反映される ON/OFF 設定を提供する。
- 使う場面：`SettingsMobileScreen`（通知・おやすみ時間など）、`DemoSettingsWatchScreen`（`SwitchButton`）。
- 出し分け：心拍の通知はウォッチに届くため、スマホではウォッチがある人（接続中、心拍を受け取り済み、または初回に「持っている」と回答）にだけ通知の行を出し、補足に「通知はウォッチに届きます」を添える。それ以外は、押せない案内の行「心拍の通知には Pixel Watch が必要です」1 つに置き換える。
- 使わない場面：複数値の選択。
- 状態：ON / OFF（行全体 `Modifier.toggleable` または Wear `SwitchButton`）。
- 狙い：小さなトグルを狙わせず、どの領域をタップ・音声操作しても確実に切り替えられる。
- アート方針との対応：標準 M3 `ListItem` + `Switch` / Wear `SwitchButton`。
- バリエーション：補足説明（`supportingContent` / `secondaryLabel`）の有無。時刻などの数値は、見出しのかっこに入れず補足に出す（§5 の改行の決まり）。
- 実装の場所：`mobile/.../ui/screens/SettingsMobileScreen.kt`（`ListItem`＋`Switch`＋`toggleable`）、`wear/.../ui/WatchScreens.kt` (`SwitchButton`)
- 登録日と経緯：2026-11-17 棚卸しにより登録。

### AlertAmountChoices
- 役割：通知の回数を、言葉で書いた 4 つから選ぶ（多め +10／ふつう +15／少なめ +20／かなり少なめ +25 bpm）。
- 使う場面：`SettingsMobileScreen` の通知セクション（通知がオンのとき）。
- 使わない場面：Wear 画面（手首の狭い操作面には不向きなため Mobile 側へ集約）。
- 状態：選択中／非選択（行全体 `Modifier.selectable`）。「早める条件を見る」の開閉。
- 狙い：どちらで通知が増えるかを読むだけで分かるようにする。下の注記は 1 文にして、早める条件の詳細は開いたときだけ出す。開く行は黒い文字＋下向きの矢印にする（右向きは別の画面に移る行に使う）。
- アート方針との対応：M3 `ListItem` + `RadioButton`。開く行のアイコンは今日の余裕と同じ `waves`。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/SettingsMobileScreen.kt` (`AlertAmountChoices`)
- 登録日と経緯：2026-11-17 に `SettingsThresholdSlider`（両端が「敏感／控えめ」のスライダー）として登録。2026-12-15 どちらで通知が増えるか分からないという指摘で、選択肢に置き換えた。保存する値（+10〜+25）は変えない。

### SettingsNavigationRow
- 役割：設定から別の画面を開く行。
- 使う場面：`SettingsMobileScreen`（健康データ・データとプライバシー・はじめの案内を見る・見本の画面を試す）。
- 使わない場面：その場で開閉する行（下向きの矢印にする）、ON/OFF（`SettingsSwitchRow`）。
- 状態：通常／状況の 1 行あり（未設定・連携中、表示中の見本）。
- 狙い：押せる行はすべて同じ形（黒い文字＋アイコン＋右向きの矢印）にし、緑の見出しと分ける。
- アート方針との対応：標準の `ListItem`。
- バリエーション：補足の有無。
- 実装の場所：`mobile/.../ui/screens/SettingsMobileScreen.kt` (`SettingsNavigationRow`)
- 登録日と経緯：2026-12-15 開閉式の見出しを、別の画面を開く行に置き換えて登録。

### SettingsSubScreen
- 役割：設定から開く画面の共通の枠（題・もどる・スクロールする本文、幅は 720dp まで）。
- 使う場面：`SettingsHealthScreen`、`SettingsSampleScreen`。
- 使わない場面：下タブのある最初の 3 画面。
- 状態：なし。下タブは出さない（気持ちの詳細と同じ）。
- 狙い：戻り方をどの画面でも同じにする。
- アート方針との対応：M3 `TopAppBar` と `arrow_back`。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/SettingsMobileScreen.kt` (`SettingsSubScreen`)
- 登録日と経緯：2026-12-15 健康データと見本の画面を分けるときに登録。

### BreathingCycleDots
- 役割：4-2-6 呼吸の 5 回のうち何回目かを静かに伝える。1 回の中の進みはペットの呼吸と指示文が伝え、この部品は持たない。
- 使う場面：`BreathingMobileScreen`、`BreathingWatchScreen`。
- 使わない場面：他画面（オンボーディングの進捗は `OnboardingWindowDots`）。
- 状態：済（塗り）／今（横長の塗り）／これから（輪郭だけ）。完了画面では出さない。
- 狙い：あと何回で終わるかの見通しだけを渡し、視線をペットに残して「合わせるだけでいい」と感じてもらう（仮説）。
- アート方針との対応：`secondary`（青磁）と `outline`（背景との比 3:1 以上。塗りは 5.9:1 以上、輪郭はスマホ 4.0:1・Wear 3.0:1）。色だけに頼らず形でも区別する。TalkBack には「5セット中 n セット目」を読み、指示文の読み上げも「吸う」の始まりで何回目かを添える。
- バリエーション：Mobile と Wear で同じ形（点の間隔だけ 8dp／6dp）。
- 実装の場所：`mobile/.../ui/screens/BreathingMobileScreen.kt` (`BreathingCycleDots`)、`wear/.../ui/WatchScreens.kt` (`WearBreathCycleDots`)
- 登録日と経緯：2026-11-17 に呼吸の進捗表示として登録。2026-12-14 の監査対応でバーと残り秒数を外し、点だけにした。動きを減らす設定ではペットが伸縮しないため、この部品とは別に残り秒数を出す。Wear は小さい画面（高さ 225dp 未満）でペットと間隔を詰め、呼吸中の「やめる」と完了の「もどる」まで 1 画面に収める。

### OmamoriTopAndNavChrome
- 役割：モバイルの現在地表示と 3 つのトップレベル画面（いま・きろく・設定）間の移動を担う。
- 使う場面：`MainActivity` のトップレベルルート（呼吸画面では非表示）。
- 使わない場面：`BreathingMobileScreen`（集中タスクのため隠す）、`PrivacyRationaleActivity`（標準戻る `TopAppBar`）。
- 状態：Compact（`NavigationBar`）／Medium・Expanded（`NavigationRail`）、選択中（Rounded）／非選択（Outlined）。アイコンは いま＝`home`、きろく＝`history`、設定＝`settings`。
- 狙い：画面幅が変わってもナビゲーション順と選択状態を維持し、タブ名・タイトルを明確にする。
- アート方針との対応：スクロール連動 `CenterAlignedTopAppBar`＋兄弟間クロスフェード遷移。
- バリエーション：ウィンドウ幅 `< 600dp` vs `>= 600dp`。
- 実装の場所：`mobile/.../MainActivity.kt`
- 登録日と経緯：2026-11-17 棚卸しにより登録。

### OnboardingWindowDots
- 役割：総ページ数を意識させず、現在地と前後ページの存在だけを静かに示す。
- 使う場面：`OnboardingScreen` 上部ヘッダー中央のみ。
- 使わない場面：本体の呼吸画面・設定・履歴画面。
- 状態：先頭（右端縮小）／中間（両端縮小）／末尾（完了点灯）。タップジャンプ不可、TalkBack 装飾除外。
- 動き：点灯位置が動くか、窓がずれる区間ではドットの列全体が 1 つ分滑る。どのページでも必ずどちらかが起きる（止まって見えるページを作らない）。
- 狙い：ページ数を数えて離脱する認知負荷を防ぎ、「1歩ずつ進んでいる」テンポ感を保つ。
- アート方針との対応：主色 `primary`（現在・完了）＋ `outlineVariant`（未到達）、240ms の穏やかな位置・幅・色の遷移（Reduced Motion 時は即時）。
- バリエーション：文字が大きく「もどる」「スキップ」と横に並ばないときは、`OnboardingScreen` の上部（`OnboardingHeader`）がドットを次の段に回す。ボタンの語は欠けさせない。
- 実装の場所：`mobile/.../ui/screens/OnboardingComponents.kt` (`OnboardingWindowDots`)。各ドットの位置・大きさ・濃さは `:shared` の `computeWindowDotLayout` が決める。
- 登録日と経緯：2026-11-17 初心者向けオンボーディング新設に伴い新規ゲート（狙い・流用検討・統一感確認）を通過して登録。2026-12-13 に列が滑る動きを追加（中間ページで進捗が止まって見えたため）。

### OnboardingChoiceCard
- 役割：悩み・環境・振動の好みを「次へボタンなし」で直感的に選ばせる 3 択専用カード。
- 使う場面：`OnboardingScreen` の質問ページ（#2, #3, #7）。
- 使わない場面：設定画面の ON/OFF 項目（`SettingsSwitchRow` を使用）。
- 状態：通常（`surfaceContainerLow`）／選択・押下（`primaryContainer` + 軽い弾み + チェックアイコン）／遷移中ロック（選ばなかった側は濃さ 0.65。薄い間も文字は 4.5:1 以上）。
- 狙い：タップした瞬間の気持ちいい手応えで「自分のために整えられている」実感を作る。
- アート方針との対応：`shapes.large` と `primaryContainer` / `surfaceContainerLow` の低刺激ロールを継承。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/OnboardingComponents.kt` (`OnboardingChoiceCard`)
- 登録日と経緯：2026-11-17 初心者向けオンボーディング新設に伴い新規ゲートを通過して登録。

### WatchSetupGuideCard
- 役割：ウォッチを持っていると答えた人に、心拍がまだ一度も届いていない間、つなぎ方への入口を控えめに出す。手順はここには書かない。
- 使う場面：`HomeMobileScreen`（`HAS_WATCH` 選択かつ心拍が一度も届いていない・非デモ・未非表示時のみ）。`DayReserveCard` が出る日は譲る（Health Connect の案内より先）。
- 使わない場面：スマホ単体モード選択時、一度でも心拍が届いたあと、他タブ。
- 状態：見出し＋「つなぎ方を見る」「閉じる」。「閉じる」は保存し、以後は設定の通知欄が入口になる。案内設定をリセットすると、心拍が届いた記録も消えて入口が戻る。
- 狙い：何をすればよいかを 1 つのボタンで示し、ホームを手順の文で圧迫しない。
- アート方針との対応：`HealthConnectRecoveryCard` と同じ `OutlinedCard`（`shapes.large` + `TextButton` 2 つ）。塗りボタンを使わず主役の主ボタンと競合させない。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/HomeMobileScreen.kt` (`WatchSetupGuideCard`)
- 登録日と経緯：2026-11-17 情報削減監査により初期折りたたみ式へ改善して登録。2026-12-15（苦手な人の目線のレビュー）：折りたたみの 3 行と「非表示」だけで先へ進めなかったため、「ウォッチをつなぐ」画面への入口にした。

### WatchPermissionNoticeCard
- 役割：ウォッチでバックグラウンドの心拍の許可がなく、アプリを閉じている間は測れないことを伝える。スマホからは許可できないので、ウォッチでやることを 1 文で言う。
- 使う場面：`HomeMobileScreen`（ウォッチが「許可がない」と知らせてきた間だけ。体験デモでは出さない）。ほかの案内（`DayReserveCard`・`WatchSetupGuideCard`・Health Connect）より先に出す。設定の通知欄の先頭にも、同じ文を押せない行で出す。
- 使わない場面：おやすみ時間で休んでいるとき（ホームの状態の説明文が「おやすみ時間です。7:00から見守ります。」と言う）。
- 状態：見出し＋説明。ボタンと「閉じる」は置かない（ウォッチで許可すると消える）。
- 狙い：文字盤のペットが灰色のままになる理由と、直し方をスマホでも分かるようにする。
- アート方針との対応：`HealthConnectRecoveryCard` と同じ `OutlinedCard`。押せるものがないので塗りと影は足さない。
- バリエーション：なし。
- 実装の場所：`mobile/.../ui/screens/HomeMobileScreen.kt` (`WatchPermissionNoticeCard`)
- 登録日と経緯：2026-12-22 新規。許可がないと文字盤が灰色のままになるのに、スマホには何も出ていなかった。

### WatchPermissionCard
- 役割：Wear ホームで、足りない許可と、押すと頼めるボタンを 1 枚にまとめる。
- 使う場面：`HomeWatchScreen`。センサーの許可がないとき（「センサーを許可してください」）と、バックグラウンドの心拍の許可がないとき（「閉じている間は測れません」「文字盤のペットが灰色のままになります。」「心拍を許可する」）。センサーの許可を先に出し、2 枚は同時に出さない。
- 使わない場面：体験デモ。設定画面（設定には「アプリを閉じて見守る」のボタンがある）。
- 状態：見出し＋説明＋操作の語。カード全体が押せる。
- 狙い：アプリを開いている間は測れてしまうので、閉じると灰色になることをホームで先に伝える。
- アート方針との対応：`tertiaryContainer` の `Card`（注意の面）。
- バリエーション：なし。
- 実装の場所：`wear/.../ui/WatchScreens.kt` (`WatchPermissionCard`)
- 登録日と経緯：2026-12-22、センサーの許可のカードを共通化し、バックグラウンドの心拍の許可にも使うようにした。

### WatchSetupScreen
- 役割：ウォッチの状況（つながっていない・アプリがない・心拍が届かない・届いた）を見分けて、いまやることを 1 つだけ出す。
- 使う場面：「ウォッチをつなぐ」画面（ホームの `WatchSetupGuideCard` と、設定の通知欄の行から開く）。
- 使わない場面：ホームや設定の中への埋め込み（入口の行だけを置く）。
- 状態：確認中／手順 1（スマホとつなぐ。「Pixel Watch アプリを開く」と「もう一度確かめる」）／手順 2（ウォッチにアプリを入れる）／手順 3（ウォッチで許可して手首につける）／完了（「つながりました」と「もどる」）。いまの手順だけに説明と操作を出し、済みは `check`、これからは番号と見出しだけ。開いている間は 5 秒ごとに確かめ直し、ひとりでに次へ進む。「もう一度確かめる」で進めないときは「まだ…」を読み上げる。
- 狙い：順番と今の場所が分かり、次に押すものを迷わない。
- アート方針との対応：塗りボタンは 1 つまで（手順 1 の「Pixel Watch アプリを開く」か完了の「もどる」）。面を重ねず、番号の丸と余白で分ける。
- バリエーション：なし。ウォッチ版を Google Play で公開したら、手順 2 に「ウォッチでストアを開く」を足す。
- 実装の場所：`mobile/.../ui/screens/WatchSetupScreen.kt`（状況の判定は `mobile/.../data/WatchSetup.kt`）
- 登録日と経緯：2026-12-15 苦手な人の目線のレビュー（ウォッチのつなぎ方が分からない）で登録。

---

## 統合候補・重複の記録

| 似ているパーツ | 正本に選ぶもの | 理由 | 統合の状態 |
| --- | --- | --- | --- |
| Settings 内の注意カード と PrivacyRationale 内の注意カード | `WellnessNoticeCard`（`MobileScreenCommon.kt`） | 同一メッセージ・同一構造の `OutlinedCard` の重複をなくしデザインを一貫させるため | 完了（2026-11-17）。のちに設定側は短い 1 文に置き換え |
| Settings 各セクション見出し と DemoModeSelector 見出し と 履歴セクション見出し | `SectionHeader`（`MobileScreenCommon.kt`） | パディングとタイポグラフィの揺れをなくし画面間のリズムを揃えるため | 完了（2026-11-17） |
| 設定の区切り線＋`ListItem` の見出し と `SectionHeader` | `SectionHeader`（開閉するまとまりは `CollapsibleSectionHeader`） | 同じ画面に見出しの形が 3 通りあったため | 完了（2026-12-14） |
| `OmamoriPetMobileAvatar` と `OmamoriPetWearAvatar` | `:shared` の `PetEyeScripts` / `PetPalette` を正本とし、両描画はそれを読む | 手書きの数値が両モジュールでずれていたため（CALM の待ち時間、気持ち・心拍高め時の目の形）、Compose 非依存の純データとして 1 か所に寄せた | 完了（2026-12-11） |

---

## 廃止・削除したパーツ／要素（3問テストによる整理）

| パーツ／要素名 | 廃止日 | 理由 | 代替・残した手段 |
| --- | --- | --- | --- |
| `HeroStatusCard` 内の動作状態ピル背景枠 (`Surface`) | 2026-11-17 | ボタンや操作タグに誤認されやすく、主役（ペット＋状態＋心拍＋呼吸CTA）から視線を奪っていたため | 枠なしの静かなアイコン＋テキスト行へ簡素化 |
| `HeroStatusCard` 副ボタンの `OutlinedButton` 枠強調 | 2026-11-17 | 主ボタンの直下に枠線ボタンが同幅で並ぶと「2つの主行動」に見えて3秒テストで迷いを生むため | 控えめな `TextButton` に強弱を戻した |
| `AiReflectionCard` ヘッダー右上のシステム出典ラベル | 2026-11-17 | タイトルと同じ高さで競合し、一番見せたい「寄り添いの本文」よりシステム都合が目立っていたため | フッター行の控えめな位置へ移動 |
| `AiReflectionCard` の定型文「そばにいます。」・定型文の端末の更新ボタン・準備中と準備失敗の表示 | 2026-12-14 | どの状態でも同じ文で、更新を押しても変わらず、進み具合は設定の行が伝えているため | 中身がないときはカードを出さない（ペットがそばにいることを伝える） |
| `BreathingMobileScreen` のテキスト `· $cycle / $totalCycles` | 2026-11-17 | 下の5ドットインジケータと意味が重複しており、呼吸中の数字ノイズになっていたため | ドットインジケータ（＋TalkBack説明）へ一本化 |
| Wear 設定画面のテキスト流用ボタン（`"通知: オン"`, `"✓ $label"`） | 2026-11-17 | パーツの役割がテキストに依存しており、Wear M3 標準コントロールとの統一感を欠いていたため | Wear M3 `SwitchButton` / `RadioButton` へ置換 |
| `FeelingRecordDialog`（気持ち記録の 3 択ダイアログ） | 2026-12-11 | 依頼 4（メンタルの参考）の中核行為が文字だけのテキストボタンの奥に隠れ、記録のたびに 2 段階の操作だったため | `FeelingQuickRecordRow`（主役カード内の 1 タップ列） |
| 「きろく」の「きょうの深呼吸 · N 回」サマリーカード | 2026-12-11 | 今日の回数だけでは「最近の自分」が読めず、依頼 4（メンタルの参考）を満たす俯瞰が無かったため | `WeekGlanceCard`（この 7 日。今日の回数は括弧で残す） |
| 呼吸画面のフェーズ進捗バーと残り秒数（Mobile・Wear）、Wear の `N/5回目` 表記 | 2026-12-14 | ペットの大きさ・点と同じ意味の進捗を何重にも出していて、主役から視線が離れていたため | ペットの呼吸と `BreathingCycleDots`（残り秒数は動きを減らす設定のときだけ） |
| Wear タイルの「計測を待っています」とミント色の心拍の数値 | 2026-12-14 | 見出し「待機中」と同じ意味で、数値の色がホームと違ったため | 見出し「待機中」と `onSurface` の数値 |
| Wear ホームの「計測を待っています」の枠 | 2026-12-14 | すぐ上の見出し「待機中」と同じ意味で、深呼吸のボタンを下へ押し出していたため | 見出し「待機中」（未装着のときだけ「未装着」の枠を出す） |
| 記録詳細の月齢表示 | 2026-12-11 | 根拠の薄い相関を誘い、「参考にする」判断材料として弱いため | なし（気圧は折りたたみ内に残す） |
| Mobile 設定の表情プレビュー静止画（`pet_calm` / `pet_strain_*` の `Image`） | 2026-12-11 | 動くペットの魅力を伝えられず、ホームと別の見た目になっていたため | `OmamoriPetMobileAvatar` を 4 状態で並べる動くプレビュー（静止画は Wear プレビュー・Tile・オンボーディングで継続使用） |
| 設定の Health Connect「許可」ボタン 4 つと「n/3」「n/4」の表示 | 2026-12-14 | 何を許すボタンなのか分かりにくく、数の記号が意味を伝えなかったため | `HealthDataItem`（状況は文）と生理周期の行 |


### ウォッチフェイスの状態の言葉と左右の弧ゲージ

- 中央の枠は状態の言葉だけを大きく出す（言葉は `ART_DIRECTION.md` §3「文字盤の状態の言葉」）。値がないときは「待機中」、計測を休んでいるときは「おやすみ中」「許可が必要」。歩行・運動中とそのあと落ち着くまでは、動き出す前の言葉を `outline` で残し、下に小さくアイコンと「活動中」「ひと休み中」を添える（動きは `RANGED_VALUE` の下限で渡す。0＝なし、-1＝活動中、-2＝ひと休み中）。軽い動きの間は、じっとしているときと同じ言葉を出す。
- 上部の切り絵は、ペットの状態（スロット1の `RANGED_VALUE`）で色違いの画像に切り替わる：`paper_green`・`paper_yellow`・`paper_red`・`paper_purple`・`paper_gray`・`paper_mist`。値が届く前と、他社のコンプリケーションに替えたときは夕暮れの `paper_dusk` のまま。スロット1の範囲は切り絵全体（300×116）で、背景をタップしてもウォッチアプリが開く。
- 左のふちは心拍（ハートと数字）、右のふちは前夜の睡眠スコア（月と数字）。弧は66度・太さ8で、下から上へ伸びる。心拍は40〜140 bpm、睡眠スコアは0〜100。値がなければ下地の弧と「--」だけにする。アイコンは白で、ふだんは塗り、心拍が高め（ペットが黄・赤・紫）のハートと目標より短い睡眠の月は輪郭だけ。数字は `onSurface` のまま、弧に色を付ける：心拍は淡い赤み `#EAA6AD`、睡眠は青み `#9DBBEA`、前夜の睡眠が本人の目標（スマホの設定「睡眠の目標」。5〜9時間を30分ごと、初めは7時間）より短ければ朱に近い赤み `#EE8168`。心拍の高さやスコアの点数では変えない。
- `WatchFaceHeartRateComplicationService` が数値を text、状態の言葉をタイトルとして渡し、枠（スロット3）はタイトル、左のゲージ（スロット4）は数値を使う。種類は `RANGED_VALUE` を既定にし、値には測った bpm を 30〜200 に丸めたもの（未装着・未計測は 0）を入れる。心拍が高めなら 0.5 を足して知らせる。ハートはこの間隔で1拍に大小2回、7%までふくらむ（0なら止める。常時表示では静止）。
- 右のゲージ（スロット5）は `SleepScoreComplicationService`。スコアはスマホが `PhoneBaselinePayload` で送り、スマホの現地時間で次の0時に下ろす。スマホ側で睡眠の記録を読み直したときに届く。睡眠が目標より短いかは `RANGED_VALUE` の下限で渡す（0＝記録なし、-1＝足りている、-2＝短い）。
- 心拍の弧は、測れている間だけハートと同じ間合いで1拍に大小2回、太さ+4・先端+3度までふくらむ。140 bpmの上端は越えない。常時表示では弧ごと隠す。
- 他社のコンプリケーションに替えたときは、その値の範囲でゲージを描き、提供元のアイコンと文字を出す。
- 電池は時計本体の `BATTERY_PERCENT` を図柄と数字だけで出し、日付の右に並べる。言葉の枠より下（450座標で y=330 より下の中央）は、OSが通知や充電のアイコンを重ねるため、情報を置かない。アンビエントでは背景を黒にし、外周リング・言葉の枠の塗り面・左右の弧を隠して文字とアイコンを減光する。通常表示の文字は濃さ 255、常時表示の読ませる文字は黒地で 4.5:1 以上（`alpha` 160 以上）にする。
- 実装の場所：`watchface/src/main/res/raw/watchface.xml`、`wear/.../complication/OmamoriComplications.kt`、`WatchFaceHeartRateDisplay.kt`。
- 色の出どころ：Wear の画面とタイルは `wear/.../ui/OmamoriWearTheme.kt` を読む。ウォッチフェイス（Watch Face Format）はテーマを参照できないため、同じ値を `watchface.xml` とプレビュー（`watchface_preview.xml`）に手で写している。テーマにない値はペットの固有色と目の白、常時表示の黒だけで、`WatchFaceColorTest` が照合する。テーマの色を変えるときは写しも直す。
- 決定日：2026-11-22。本人が比較案2（下部の弧ゲージ）と電池表示の下寄せを採用した最終モックアップに基づく。左右のゲージと言葉の枠は 2026-12-22 に本人が「ふちに沿うゲージ」の案を採用。同日、下部の電池の弧は通知アイコンに隠れるため、本人の指定でなくした。図柄と数字も実機で隠れたため、日付の右へ移した。

### ウォッチフェイスのペットの動き

- ペットの体と目は、状態の値（`RANGED_VALUE`）に応じた強さで動く。おだやか：浮き沈み1.9px・傾き2.5°・視線±2.2px・まばたき。心拍が少し高め：1.4px・1.5°。赤・紫：0.8px・傾きなし。待機中：0.9pxだけ。深呼吸：2.4px・傾き1°。
- 常時表示（Ambient）では止める。式は `watchface.xml` の `pet` グループ。`max()` は使えない（描かれなくなる）。

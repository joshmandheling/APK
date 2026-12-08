# 車用自動啟動

連上指定藍牙 → 開啟 App 1(神盾)→ 等待數秒 → 開啟 App 2(Google 地圖)。
與該藍牙斷線 → 回桌面並盡力關閉 App 1。

## 打包(GitHub)
1. 在 github.com 建立儲存庫,用網頁「Add file → Upload files」上傳本資料夾**全部內容**
   (包含隱藏資料夾 `.github`,若網頁拖曳不到,請改在網頁手動建立 `.github/workflows/build.yml`)。
2. 到 Actions 分頁,等 Build APK 執行完成(約 3~5 分鐘)。
3. 開啟該次執行,在 Artifacts 下載 `CarLauncher-debug-apk`,解壓縮得到 APK。

## 手機設定(小米 HyperOS)
- 安裝 APK(允許安裝未知來源)。
- 開啟 App:允許「附近裝置」權限,選藍牙、App、秒數,按「授權:顯示在其他應用程式上層」,再儲存。
- 設定 → 應用程式 → 應用程式管理 → 車用自動啟動:
  - 自啟動:開啟
  - 省電策略:無限制
  - 其他權限:「後台彈出介面」開啟

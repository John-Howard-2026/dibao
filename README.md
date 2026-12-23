# 地堡浏览器 (Dibao Browser)

一个简单的 Android 浏览器，基于系统 WebView 实现，仅作为一个轻量的浏览器外壳使用。

代码结构简单、没有第三方依赖，方便按自己的需要随意修改。

## 功能

- 地址栏 / 前进后退 / 刷新 / 多窗口
- 书签、历史记录、Bing 默认搜索
- 长按链接与图片菜单、页内查找、桌面版网页
- 图片提取、媒体资源提取、HLS 分片下载合并、多线程下载与下载管理
- 无痕模式、元素屏蔽、网站权限管理、清理本站数据
- 自定义首页、恢复上次会话

## 构建

- 包名：`com.dibao.app`
- minSdk 21 / targetSdk 34
- 纯 Android SDK 原生 Java 项目，无第三方库；Gradle 或 `javac + d8 + aapt2 + apksigner` 均可构建

## 下载

APK 见仓库 Releases 页面。

## 许可

MIT License，可自由修改与再分发。

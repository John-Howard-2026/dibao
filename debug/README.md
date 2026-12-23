# Debug 版保留代码

主版本已移除崩溃日志与文件日志写入。需要排查问题时：

1. 把本目录的 `GlobalApplication.java` 与 `LogUtil.java` 复制回
   `app/src/main/java/com/dibao/app/`（覆盖空的 LogUtil）。
2. 在 `AndroidManifest.xml` 的 `<application>` 上添加：
   `android:name=".GlobalApplication"`
3. 重新编译即可。日志与崩溃文件会写到 `Download/rizhi/`：
   `dibao_started.txt`（启动标记）、`dibao_crash.txt`、`crash_*.txt`、`dibao.txt`。

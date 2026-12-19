# 校园循环 · 公网演示启动器

此目录提供 Windows 下的一键公网演示脚本。它启动隔离的 MySQL 演示库、美化版 `campus-loop.war` 与临时 HTTPS 隧道，不修改业务源码。

## 推荐：一键启动

双击 `start-demo.cmd`，或在项目根目录终端运行：

```powershell
.\public-access\start-demo.cmd
```

也可以兼容地运行旧入口 `public-start.cmd`，现在它也会调用同一套完整启动流程；PowerShell 脚本入口是 `start-demo.ps1`。

完整启动约需 15–40 秒，过程会显示三个阶段：

```text
[1/3] Checking MySQL on 127.0.0.1:3307 ...
[2/3] Checking campus-loop on http://127.0.0.1:18080 ...
[3/3] Starting the public HTTPS tunnel watchdog ...
Campus Loop public demo is RUNNING
Public URL: https://xxxxxxxx.srv.us/
```

看到 `RUNNING` 后浏览器会自动打开公网地址。**启动窗口会一直保持运行并每 2 秒检查服务状态**，这是正常现象：它既是状态窗口，也是停止入口。按 `Ctrl+C` 或关闭窗口后，隐藏的本地服务可能仍在运行，请用下面的停止脚本清理。

## 停止

```powershell
.\public-access\stop-demo.cmd
```

它会停止隧道看护进程、SSH 子进程、启动器记录的 Java 应用进程，并通过 `mysqladmin shutdown` 正常关闭隔离的 MySQL。

## 为什么旧版 start 会“一闪就结束”

旧版 `public-start.cmd` **只负责建立公网隧道**，要求本地 WAR 与 MySQL 已经启动。演示进程被关闭后，运行旧脚本会检查 `http://127.0.0.1:18080/api/health` 失败并立即退出；`.cmd` 又没有暂停提示，双击时窗口就会自动关闭。现在：

- `start-demo.cmd` 会真正依次启动数据库、应用、隧道；
- 成功时保持窗口与看护进程运行，不会自动退出；
- 失败时错误提示会暂停在窗口中，同时应用日志位于 `D:\dsh\_ui_runtime\public\demo-app.stdout.log` 与 `demo-app.stderr.log`；
- 隧道看护 `run-tunnel-loop.ps1` 会在 `srv.us` 关闭长时间会话后自动重连，并把新地址写回地址文件。

## 查看公网地址

- 启动窗口的 `Public URL: ...` 一行；
- 文本文件 `D:\dsh\_ui_runtime\public\managed\public-url.txt`；
- 副本 `D:\dsh\_ui_runtime\public\public-endpoint.txt`。

```powershell
Get-Content 'D:\dsh\_ui_runtime\public\managed\public-url.txt'
```

免费 `srv.us` 的随机地址可能随重连改变，始终以上述文件和启动窗口的最新输出为准。隧道进程、MySQL 或应用被手动取消后地址会暂时不可用；用 `start-demo.cmd` 重新启动即可。

## 运行记录与低层脚本

- `D:\dsh\_ui_runtime\public\demo-app.stdout.log` / `demo-app.stderr.log`：应用输出和错误；
- `D:\dsh\_ui_runtime\public\managed\tunnel-history.log`：隧道的启动、地址分配、断开与重连记录；
- `D:\dsh\_ui_runtime\public\managed\*.pid`：启动器记录的进程号；
- `public-start.ps1` 与 `public-stop.ps1` 保留为低层隧道脚本，一般不需要直接调用。

## 安全提示

- 公网演示使用隔离的 `campus_loop` 演示库与演示账号，不包含真实用户数据。`demo_admin`、`demo_club` 密码是随机值；所有演示账号信息仅保存在本机 `D:\dsh\_ui_runtime\public\demo-credentials.txt`，未写入源码或公开页面。
- 不要把此公网演示直接用于生产或导入真实用户、手机号、学号等个人信息。免费隧道的 TLS 在服务端终止；正式部署请使用自己的域名、HTTPS 证书、反向代理、访问控制和受管数据库。
- 免费隧道可能限速、断开、重新分配地址或停止服务，不是固定生产域名。

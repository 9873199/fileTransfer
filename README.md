# 局域网文件传输助手

一款无需中心服务器的局域网文件传输工具，自动发现同网段设备，支持点对点文件发送、断点续传，类似飞秋（FeiQ）。

## 功能特性

### 用户发现
- 启动后通过 UDP 广播上线消息
- 同网段其他运行实例自动更新在线用户列表
- 显示用户昵称、IP地址、计算机名
- 心跳机制：每5秒广播，超时15秒标记离线

### 文件传输
- 右键选择在线用户发送文件或文件夹
- 接收方确认后开始传输
- 显示传输速度、剩余时间
- 支持暂停/继续传输
- 断点续传：传输中断后下次重连自动从断点继续
- 最大单文件支持4GB
- 文件夹自动打包为ZIP发送
- 支持2个并发传输

### 聊天功能
- 附带简单文本聊天
- 聊天记录保存到本地数据库

### 传输历史
- 记录已发送和接收的文件
- 支持查看传输历史记录

## 技术栈

- **Java 17** - 编程语言
- **JavaFX 17** - 图形界面
- **H2 Database** - 本地数据存储
- **Jackson** - JSON序列化
- **Maven** - 项目构建

### 网络通信
- **UDP广播**：用户发现、心跳检测
- **TCP传输**：文件传输、聊天消息

## 项目结构

```
fileTransfer/
├── pom.xml                          # Maven配置
├── src/
│   └── main/
│       ├── java/
│       │   └── com/filetransfer/
│       │       ├── MainApp.java                # 主程序入口
│       │       ├── controller/                 # 控制器
│       │       │   ├── MainController.java
│       │       │   ├── SettingsController.java
│       │       │   ├── TransferCellFactory.java
│       │       │   └── TransferConfirmController.java
│       │       ├── dao/                        # 数据访问层
│       │       │   ├── AppConfigDao.java
│       │       │   ├── ChatMessageDao.java
│       │       │   ├── DatabaseManager.java
│       │       │   └── TransferRecordDao.java
│       │       ├── entity/                     # 实体类
│       │       │   ├── AppConfig.java
│       │       │   ├── ChatMessage.java
│       │       │   ├── TransferRecord.java
│       │       │   └── User.java
│       │       ├── model/                      # 视图模型
│       │       │   ├── ChatMessageViewModel.java
│       │       │   └── TransferViewModel.java
│       │       └── network/                    # 网络模块
│       │           ├── BroadcastMessage.java
│       │           ├── ChatService.java
│       │           ├── DiscoveryService.java
│       │           ├── FileReceiver.java
│       │           ├── FileSender.java
│       │           ├── TransferListener.java
│       │           ├── TransferManager.java
│       │           └── TransferProtocol.java
│       └── resources/
│           └── fxml/                           # 界面布局
│               ├── main.fxml
│               ├── settings.fxml
│               └── transfer_confirm.fxml
└── README.md
```

## 快速开始

### 环境要求
- JDK 17 或更高版本
- Maven 3.6+

### 编译运行

1. **编译项目**
```bash
mvn clean compile
```

2. **运行项目**
```bash
mvn javafx:run
```

3. **打包可执行Jar**
```bash
mvn clean package
```

打包后在 `target` 目录下生成 `lan-file-transfer-1.0.0.jar`，可直接运行：
```bash
java -jar lan-file-transfer-1.0.0.jar
```

## 使用说明

### 启动程序
- 首次启动会自动生成默认配置
- 默认端口：传输端口 9000，广播端口 9001
- 默认下载路径：用户下载目录下的 FileTransfer 文件夹

### 用户发现
- 启动后程序会自动发送UDP广播
- 同网段内其他运行本程序的设备会自动发现彼此
- 左侧列表显示所有在线用户

### 发送文件
1. 右键点击目标用户
2. 选择"发送文件"或"发送文件夹"
3. 选择要发送的文件/文件夹
4. 对方确认接收后开始传输

### 接收文件
1. 收到传输请求时会弹出确认对话框
2. 点击"接受"开始接收，点击"拒绝"拒绝传输
3. 文件保存到设置的下载路径

### 传输控制
- 在"传输进度"标签页查看当前传输状态
- 点击"暂停"暂停传输，点击"继续"恢复传输
- 点击"取消"取消传输

### 聊天功能
1. 选择左侧用户列表中的用户
2. 在聊天框输入消息，按回车或点击"发送"
3. 聊天记录自动保存到本地数据库

### 设置
1. 点击右上角"设置"按钮
2. 可修改：昵称、传输端口、广播端口、下载路径、最大并发传输数
3. 修改端口需要重启程序生效

## 配置说明

配置保存在 H2 数据库中（data/filetransfer.* 文件），默认配置：

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| 昵称 | User_当前系统用户名 | 显示在用户列表中的名字 |
| 传输端口 | 9000 | TCP文件传输端口 |
| 广播端口 | 9001 | UDP用户发现端口 |
| 下载路径 | ~/Downloads/FileTransfer | 接收文件保存路径 |
| 最大并发 | 2 | 同时进行的传输任务数 |

## 注意事项

1. **防火墙**：确保防火墙允许程序使用相应端口（默认9000、9001、9002）
2. **同一网段**：用户发现仅在同一局域网网段内有效
3. **大文件**：单文件最大4GB，超过限制会提示错误
4. **文件夹**：发送文件夹时会自动打包为ZIP，接收方收到后需要手动解压
5. **断点续传**：仅支持同一文件、同一发送方的续传，需要传输记录未被删除

## 许可证

MIT License

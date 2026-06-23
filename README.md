# 振坤 AI 能效体检系统本地运行说明

本项目包含三部分：

- `frontend`：Vue 3 + Vite 前端
- `backend`：Spring Boot 2.7 + Java 11 后端
- MySQL 8：通过 `backend/docker-compose.yml` 启动，Flyway 会自动建表并写入模拟数据

## 技术栈

- 前端：Vue 3、Vite、TypeScript、Element Plus、Axios、ECharts
- 后端：Spring Boot 2.7、Java 11、Spring JDBC、Flyway
- 数据库：MySQL 8，开发机无 Docker 时可使用 `.runtime` 下的便携 MariaDB 做等价验证
- 工程验证：Maven package、Vite build、PowerShell API smoke test

## 1. 环境要求

请先安装：

- Docker Desktop
- Java 11
- Node.js 18 或更高版本

可用下面命令检查：

```bash
docker --version
java -version
node -v
npm -v
```

## 2. 启动数据库

进入后端目录，启动 MySQL：

```bash
cd backend
docker compose up -d mysql
```

默认数据库配置：

```text
Host: localhost
Port: 3307
Database: zk_energy_check
Username: zk
Password: zk123456
Root password: root123456
```

第一次启动后端时，Flyway 会自动执行 `V1` 到最新版本的迁移，创建正式表并写入演示数据。

## 3. 启动后端

仍在 `backend` 目录下运行：

```bash
./mvnw spring-boot:run
```

后端默认地址：

```text
http://localhost:8080
```

可以用下面接口检查是否启动成功：

```bash
curl http://localhost:8080/api/dashboard
```

如果返回 JSON，说明后端和数据库都正常。

## 4. 启动前端

另开一个终端：

```bash
cd frontend
npm install
npm run dev
```

前端默认地址通常是：

```text
http://localhost:5173
```

前端接口地址配置在：

```text
frontend/.env.development
```

当前内容为：

```text
VITE_API_BASE_URL=http://localhost:8080/api
```

## 5. 登录系统

浏览器访问：

```text
http://localhost:5173
```

默认账号：

```text
用户名：admin
密码：123456
```

## 6. 打包运行

前端打包：

```bash
cd frontend
npm run build
```

后端打包：

```bash
cd backend
./mvnw -DskipTests package
java -jar target/zk-energy-check-backend-0.1.0.jar
```

前端预览打包产物：

```bash
cd frontend
npm run preview
```

## 7. 常见问题

### 端口被占用

如果 `8080` 被占用，可以先查看占用进程：

```bash
lsof -iTCP:8080 -sTCP:LISTEN -n -P
```

如果 `5173` 被占用，Vite 通常会自动切换到下一个端口，例如 `5174`。

### 数据库连接失败

确认 MySQL 容器是否运行：

```bash
cd backend
docker compose ps
```

查看数据库日志：

```bash
docker compose logs mysql
```

### 想重置数据库数据

这会删除本地 MySQL volume，并重新执行 Flyway 迁移生成数据：

```bash
cd backend
docker compose down -v
docker compose up -d mysql
./mvnw spring-boot:run
```

### 前端没有请求到后端

检查：

- 后端是否在 `http://localhost:8080`
- `frontend/.env.development` 是否指向 `http://localhost:8080/api`
- 浏览器控制台是否有网络请求错误

## 8. 推荐启动顺序

```bash
# 终端 1：数据库
cd backend
docker compose up -d mysql

# 终端 2：后端
cd backend
./mvnw spring-boot:run

# 终端 3：前端
cd frontend
npm install
npm run dev
```

然后访问：

```text
http://localhost:5173
```

## 9. 带数据库数据交付给别人

只压缩 `frontend` 和 `backend` 不会包含 Docker MySQL volume 里的数据库数据。当前项目已导出一份完整数据库备份：

```text
database/zk_energy_check_demo.sql
```

交付给别人时建议包含：

```text
frontend/
backend/
database/zk_energy_check_demo.sql
README.md
```

不建议包含：

```text
frontend/node_modules
frontend/dist
backend/target
backend/.mvn/repository
backend/.mvn/apache-maven-3.9.9
backend/.mvn/apache-maven-3.9.9-bin.tar.gz
*.tsbuildinfo
.DS_Store
```

说明：`./mvnw` 会在缺少本地 Maven 时自动下载并解压 Maven，因此 GitHub 仓库不需要提交 `.mvn/repository`、解压后的 Maven 目录或 Maven 压缩包。

## 10. 从 SQL 备份恢复数据库

如果对方想使用打包时的这份数据库数据，而不是让 Flyway 重新生成数据，可以按下面步骤导入。

先启动 MySQL：

```bash
cd backend
docker compose up -d mysql
```

清空并重建数据库：

```bash
docker compose exec -T mysql mysql -uroot -proot123456 -e "DROP DATABASE IF EXISTS zk_energy_check; CREATE DATABASE zk_energy_check CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; GRANT ALL PRIVILEGES ON zk_energy_check.* TO 'zk'@'%'; FLUSH PRIVILEGES;"
```

导入备份：

```bash
docker compose exec -T mysql mysql -uzk -pzk123456 zk_energy_check < ../database/zk_energy_check_demo.sql
```

然后启动后端：

```bash
./mvnw spring-boot:run
```

说明：备份里包含 `flyway_schema_history`，后端启动后会识别当前数据库已经迁移到对应版本，不会重复执行已有迁移。

## 11. 生成交付压缩包

可在项目根目录执行：

```bash
zip -r zk-energy-check-demo-package.zip frontend backend database README.md p0_energy_upload_sample.csv \
  -x "frontend/node_modules/*" \
     "frontend/dist/*" \
     "backend/target/*" \
     "backend/.mvn/repository/*" \
     "backend/.mvn/apache-maven-3.9.9/*" \
     "*.DS_Store" \
     "*.tsbuildinfo"
```

对方解压后按本文档启动即可。

## 12. 交付前检查

后端、数据库启动后，可以在项目根目录执行接口冒烟检查：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/check_api_smoke.ps1
```

如果全部接口可用，脚本会输出：

```text
All API smoke tests passed.
```

更多交付说明见：

```text
docs/DEMO_DATA_AND_DB_DESIGN.md
docs/DELIVERY_SUMMARY.md
docs/FRONTEND_MANUAL_CHECKLIST.md
docs/PROJECT_STATUS_FOR_TEACHER.md
```

## 13. 当前 Demo 限制

- 当前数据为模拟业务数据，不是真实采集数据。
- 当前权限为轻量 Demo 权限，没有接入完整生产级 RBAC 鉴权拦截。
- 当前文件上传接口为 Demo 级实现，不等同于完整生产导入链路。
- 当前 AI 诊断以规则和模拟结果为主，不是真正的大模型在线推理。
- 当前已用便携 MariaDB 完成本地验证；Docker MySQL 8 仍需在有 Docker 的机器上做最终实机确认。

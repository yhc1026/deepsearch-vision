# DeepSearch Vision

DeepSearch 的可观测性工具：以一次端到端执行（run = OTel trace）为基本观测单元，收集执行过程（thought / plan / step / tool span）、日志、容器 CPU/内存指标，并支持规则/LLM 分析。

## 目录结构

```
deepsearch-vision/
├── backend/                     # Java 21 + Spring Boot 3 后端
│   └── src/main/resources/db/migration/V1__init.sql   # Flyway 建表
├── frontend/                    # React + Vite 前端（占位页）
└── deploy/
    ├── docker-compose.yaml      # postgres + prometheus + cadvisor + backend + frontend
    └── prometheus.yml
```

## 端口约定

| 服务 | 端口 |
|---|---|
| frontend | 3100 |
| backend（含 OTLP HTTP 接收） | 8100 |
| postgres | 5433 |
| prometheus | 9090 |
| cadvisor | 8080 |

## 接入方式

**Trace / Log（OTel OTLP/HTTP protobuf）**

deepsearch 启用埋点环境变量后推送：

```bash
VISION_ENABLED=true
VISION_OTLP_ENDPOINT=http://<vision-host>:8100     # 由 deepsearch 的 OTel exporter 拼 /v1/traces、/v1/logs
```

接收端点：

- `POST /v1/traces` → `runs / thoughts / plans / plan_steps / spans`
- `POST /v1/logs` → `logs`

span 用属性 `vision.kind`（`run / llm / plan / step / tool`）区分映射到哪张表；`run_id` 即 OTel `trace_id`。

**Metrics（Prometheus 回填）**

cAdvisor 暴露容器指标 → Prometheus 抓取（5s）→ 后端定时任务对已结束的 run 调 Prometheus `query_range` 回填 CPU、内存到 `metric_samples`（`PROMETHEUS_URL` 默认 `http://localhost:9090`）。

## 查询接口

- `GET /api/runs?limit=50`
- `GET /api/runs/{runId}`（run + thoughts + plan + planSteps + spans + metrics + analyses）
- `GET /api/runs/{runId}/logs?limit=500`

## 启动

```bash
cd deploy && docker compose up -d --build
curl http://localhost:8100/actuator/health
```

本地开发：

```bash
cd backend && mvn spring-boot:run
cd frontend && npm install && npm run dev
```

## K8s 部署

PostgreSQL 与 deepsearch 的 MySQL/Chroma 一样留在集群外宿主机 docker compose（端口 5433），集群内只部署 backend + frontend。

```bash
# 1. 宿主机起 PostgreSQL（deploy/docker-compose.yaml 里的 postgres 服务）
cd deploy && docker compose up -d postgres && cd ..

# 2. 构建镜像并导入 minikube
docker build -t vision-backend:0.1.0 backend/
docker build -t vision-frontend:0.1.0 frontend/
minikube image load vision-backend:0.1.0
minikube image load vision-frontend:0.1.0

# 3. 部署到 namespace deepsearch-vision（backend + frontend）
cd deploy/k8s
cp 02-secret.example.yaml 02-secret.yaml   # 密码需与宿主机 postgres 的 POSTGRES_PASSWORD 一致
kubectl apply -f .
```

- 集群内 backend pod 通过 `host.minikube.internal:5433` 访问宿主机 PostgreSQL（`01-config.yaml` 已配好）
- deepsearch 侧配置：`VISION_ENABLED: "true"`、`VISION_OTLP_ENDPOINT: "http://backend.deepsearch-vision.svc.cluster.local:8100"`（已加进 deepsearch `deploy/k8s/01-configmap.yaml`）
- 指标采样需要集群内 Prometheus 抓 kubelet cAdvisor，修改 `01-config.yaml` 中的 `PROMETHEUS_URL`；`PROMETHEUS_MODE=k8s` 按 `namespace=deepsearch` 的 pod 查询
- 本机查看前端：`kubectl -n deepsearch-vision port-forward svc/frontend 3100:80`
- backend Service 名 `backend`、端口 8100（OTLP `/v1/traces`、`/v1/logs` 和查询 API `/api/runs`）

## 核心表

| 表 | 说明 |
|---|---|
| `runs` | 一次端到端执行（run_id = trace_id） |
| `thoughts` | 单次思考 = 一次 LLM 调用 |
| `plans` | Planner 产出的 DAG 计划（steps 为 JSON） |
| `plan_steps` | 计划步骤执行状态 |
| `spans` | 工具调用等其它 span |
| `logs` | run 上下文内日志 |
| `metric_samples` | 归属到 run 的容器 CPU/内存采样 |
| `analyses` | 规则/LLM 分析结果 |

## 待接入

- 前端：Run 列表、Run 详情（思考时间线、Planner DAG、CPU/内存曲线、日志、分析面板）
- 分析模块：规则引擎 + LLM 分析

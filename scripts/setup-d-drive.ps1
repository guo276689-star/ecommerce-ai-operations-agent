# 在 D 盘创建项目所需数据目录（不写入 C 盘）
$ErrorActionPreference = "Stop"

$dataRoot = "D:\ecommerce-agent-data"
$dirs = @(
    "$dataRoot\postgres",
    "$dataRoot\redis",
    "$dataRoot\uploads"
)

Write-Host "正在 D 盘创建数据目录: $dataRoot"
foreach ($d in $dirs) {
    if (-not (Test-Path $d)) {
        New-Item -ItemType Directory -Path $d -Force | Out-Null
        Write-Host "  已创建: $d"
    } else {
        Write-Host "  已存在: $d"
    }
}

$projectRoot = Split-Path $PSScriptRoot -Parent
$envExample = Join-Path $projectRoot ".env.example"
$envFile = Join-Path $projectRoot ".env"

if ((Test-Path $envExample) -and -not (Test-Path $envFile)) {
    Copy-Item $envExample $envFile
    Write-Host "已复制 .env.example -> .env"
}

Write-Host ""
Write-Host "D 盘目录就绪。后续步骤:"
Write-Host "  1. 编辑 .env，填入 DEEPSEEK_API_KEY"
Write-Host "  2. 若已安装 Docker: docker compose up -d"
Write-Host "  3. 启动后端: cd backend && mvn spring-boot:run"
Write-Host "  4. 启动 AI 服务: cd ai-service && pip install -r requirements.txt && uvicorn main:app --reload"
Write-Host "  5. 启动前端: cd frontend && npm install && npm run dev"

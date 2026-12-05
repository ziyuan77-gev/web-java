# TODO / 待开发功能

以下清单来自原 Flask 项目（`TODO-2025.1.10.txt`、`TODO-2025.1.11.txt`），
用于记录尚未实现的工具页面。迁移到 Java 时**已实现全部既有页面**，本文件仅作为后续
开发计划保留。

## 已完成（随本次迁移一并提供）

编码转换器、哈希计算器、二维码生成器、JSON 格式化、正则测试、Cron 生成器、
文本差异对比、图片处理、调色板、SVG 编辑器、在线翻译、文本处理、ASCII 艺术、
IP 查询、DNS 查询、端口扫描、单位换算、日期计算器、文本分析器、颜色选择器、
Markdown 编辑器、Base64 编码器、HTML 格式化、CSS/JS 压缩、UUID 生成、
文本替换、秒表、计时器、记事本、字符/单词计数器、随机数、小费、BMI、年龄、
待办事项、摩尔斯电码、罗马数字、各类单位换算器。

## 待开发

| 分类 | 页面 |
| --- | --- |
| 基础 | `/base64_decoder` |
| 换算 | `/frequency_converter`、`/data_converter`、`/currency_converter` |
| 数学 | `/fraction_calculator`、`/percentage_calculator` |
| 金融 | `/loan_calculator`、`/mortgage_calculator`、`/compound_interest_calculator`、`/simple_interest_calculator`、`/investment_calculator`、`/retirement_calculator` |
| 健康 | `/calorie_calculator`、`/macronutrient_calculator`、`/water_intake_calculator`、`/step_counter`、`/heart_rate_calculator`、`/sleep_calculator` |
| 学习 | `/grade_calculator`、`/reading_speed_calculator`、`/typing_speed_calculator` |
| 环保 | `/fuel_efficiency_calculator`、`/carbon_footprint_calculator`、`/emissions_calculator`、`/solar_calculator`、`/wind_calculator`、`/hydro_calculator` |
| 电子 | `/battery_calculator`、`/resistor_calculator`、`/capacitor_calculator`、`/inductor_calculator`、`/circuit_calculator`、`/ohms_law_calculator`、`/voltage_divider_calculator` |

新增一个工具页面的步骤：

1. 在 `src/main/resources/templates/` 添加模板，并在 `src/main/resources/static/js|css`
   添加对应资源（页面内使用 `/static/...` 绝对路径）；
2. 在 `PageController` 中增加 `@GetMapping` 映射（纯前端工具只需返回模板名）；
3. 在 `PageRenderTest.PAGES` 中登记该路由，保证模板始终可渲染。

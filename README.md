# Java网站示例

这是一个使用Spring Boot构建的简单网站，可以显示访问者的IP地址、访问时间以及地理位置信息。

## 环境要求

- Java 11或更高版本
- Maven 3.6或更高版本

## 安装步骤

1. 编译项目
   ```bash
   mvn clean package
   ```

2. 运行项目
   ```bash
   java -jar target/web-java-1.0-SNAPSHOT.jar
   ```

3. 访问网站
   - 打开浏览器访问 http://localhost:8080

## 功能说明

- 显示访问者的IP地址
- 显示服务器时间
- 显示访问者的地理位置（国家和城市）

## 技术说明

- 使用Spring Boot框架
- 使用Thymeleaf模板引擎
- 使用ip-api.com的免费API进行IP定位
- 使用Jackson处理JSON数据

## 注意事项

- 确保GeoLite2-City.mmdb文件已正确放置在项目根目录
- 如果无法获取地理位置信息，将显示"未知" 
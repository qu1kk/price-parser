# price-parser

Многопоточный парсер и агрегатор цен на товары (Вариант 2) с мониторингом, профилированием, трейсингом и оптимизациями производительности.

## Стек
- Java 21, Spring Boot 4.1.2, Spring Data JPA, H2
- Spring Boot Actuator, Micrometer, Prometheus, Grafana
- OpenTelemetry SDK (OTLP HTTP) + Jaeger
- Apache JMeter 5.6.3, JMH 1.37, GCViewer, VisualVM
- JUnit 5 + Mockito

## Архитектура (Bounded Contexts)
- `com.example.priceparser.ingestion` - очередь `LinkedBlockingQueue(100)`, атомарная дедупликация URL (`ConcurrentHashMap.newKeySet()`), предкомпилированный regex-парсер, `scheduleWithFixedDelay`, graceful shutdown в `@PreDestroy`.
- `com.example.priceparser.catalog` - сущность `Product` с `@Index` и `product_tags`, транзакции `@Transactional`, оптимизация N+1 через `LEFT JOIN FETCH`.
- `com.example.priceparser.analytics` - бенчмарки алгоритмической сложности (`ConcurrentHashMap` vs `synchronizedMap`, `O(1)` vs `O(n)`).
- `com.example.priceparser.observability` - кастомные метрики Micrometer и настройка OpenTelemetry -> Jaeger.

## Что исправлено по замечаниям с прошлого курса
1. Код размещен в отдельном репозитории GitHub.
2. Добавлен подробный `README.md` в корень проекта.
3. Проект переименован из `demo` в `price-parser`.
4. Классы разнесены по слоям и bounded contexts.
5. Удалены учебные классы `MultithreadingTask*`.
6. Написаны юнит-тесты на все классы бизнес-логики (`6/6` passed).
7. Исправлена race condition в `addUrlToQueue()` (атомарный `add` + откат при переполнении очереди).
8. Реализован graceful shutdown в `@PreDestroy` (`shutdown()` + `awaitTermination()`).
9. `scheduleAtFixedRate` заменен на `scheduleWithFixedDelay`.
10. Убран `parallelStream()` на общем `ForkJoinPool.commonPool()` в каталоге товаров (выборка и сортировка перенесены в SQL с `@Index`).

## Основные эндпоинты
- `GET /actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`, `/actuator/threaddump`
- `POST /api/products/parse` (`{"url":"mock://item-1"}`)
- `POST /api/products/parse/sync?url=mock://item-1`
- `GET /api/products/stats`
- `POST /api/products/seed?count=500`
- `GET /answer?minPrice=500&sortBy=price_asc`
- `GET /api/products/compare-nplus1?minPrice=500`
- `GET /api/products/compare-index`
- `GET /api/analytics/complexity-bench?iterations=25000`

## Запуск
```bash
./mvnw clean test
./mvnw clean package -DskipTests
java -Xms128m -Xmx512m "-Xlog:gc*:file=gc.log:time,uptime,level,tags" -jar target/price-parser-1.0.0.jar
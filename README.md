# Price Service

Сервис опрашивает публичный Binance Spot API `/api/v3/avgPrice`, сохраняет наблюдения в PostgreSQL и отдаёт их через REST. Стек — Java 21, Spring Boot 3.5, Spring Data JPA, Flyway и PostgreSQL 17.

## Запуск

Запусти Docker и выполни в корне проекта:

```bash
docker compose up --build -d
docker compose logs -f app
```

Приложение доступно на `http://localhost:8080`. Flyway применяет миграции при старте. Первый запрос к Binance выполняется после запуска. Когда цена сохранится, `GET /api/v1/prices/latest` вернёт её. Если данных пока нет, ответ будет `404`.

Для остановки стека выполни `docker compose down`. Данные остаются в томе PostgreSQL.

Для запуска приложения из IDE или через Gradle понадобится JDK 21:

```bash
docker compose up -d --wait postgres
./gradlew bootRun
```

## API

Для запросов с периодом параметры `from` и `to` обязательны. Передавай их в ISO-8601, например `2026-09-01T12:00:00Z`. Обе границы входят в диапазон. Некорректные даты, обратный диапазон и недопустимые параметры пагинации дают `400`. Все запросы относятся к паре из `BINANCE_SYMBOL`.

```bash
API=http://localhost:8080/api/v1/prices
DAY=$(date -u +%Y-%m-%d)
FROM=${DAY}T00:00:00Z
TO=${DAY}T23:59:59.999999Z

curl -i "$API/latest"
curl -i -G "$API/average" --data-urlencode "from=$FROM" --data-urlencode "to=$TO"
curl -i -G "$API" --data-urlencode "from=$FROM" --data-urlencode "to=$TO" -d page=0 -d size=20
curl -i -G "$API/trend" --data-urlencode "from=$FROM" --data-urlencode "to=$TO"
```

| Запрос | Результат |
|---|---|
| `GET /api/v1/prices/latest` | `symbol`, `price` строкой и `fetchedAt` в UTC с точностью до секунды. При отсутствии записей — `404`. |
| `GET /api/v1/prices/average` | Среднее арифметическое сохранённых наблюдений, например `{"averagePrice": 10.2}`. При пустом периоде — `404`. |
| `GET /api/v1/prices` | `items`, `page`, `size`, `totalElements`, `hasNext`. Сортировка от новых к старым по времени, затем по ID. Нумерация с нуля, размер по умолчанию 20, максимум 100. Пустая страница возвращает `200` и пустой `items`. |
| `GET /api/v1/prices/trend` | `symbol`, границы запроса `start_date` и `end_date` в UTC, `trend`. Сравниваются последняя и первая цены по времени и ID. Возможные результаты — `UPWARD`, `DOWNWARD`, `FLAT`. Одно наблюдение даёт `FLAT`, пустой период — `404`. |

Цена хранится в `NUMERIC` и обрабатывается как `BigDecimal`. Среднее вычисляет PostgreSQL.

## Настройки

| Переменная | Значение по умолчанию | Назначение |
|---|---|---|
| `BINANCE_SYMBOL` | `BNBUSDT` | Торговая пара для опроса и чтения. |
| `BINANCE_POLL_INTERVAL` | `PT30S` | Положительная ISO-8601 длительность между завершением одного опроса и началом следующего. |
| `BINANCE_BASE_URL` | `https://api.binance.com` | Базовый URL Binance. |
| `BINANCE_POLLING_ENABLED` | `true` | При `false` опрос выключен, REST по-прежнему читает сохранённые цены. |
| `APP_PORT` | `8080` | Порт приложения на хосте при запуске через Compose. |
| `POSTGRES_PORT` | `5432` | Порт PostgreSQL на хосте при запуске через Compose. |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | `price_service`, `price_service`, `local_dev_password` | Параметры локального PostgreSQL в Compose. Образ использует их при первом создании базы в томе. |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | `jdbc:postgresql://127.0.0.1:5432/price_service`, `price_service`, `local_dev_password` | Подключение Spring при запуске вне Compose. В Compose адрес и учётные данные выставляются автоматически. |

Опрос рассчитан на один экземпляр приложения. Ошибка Binance логируется, ранее сохранённые записи остаются в базе. При `429` или `418` опрос пропускает обращения до истечения `Retry-After`. При отсутствующем или неверном заголовке резервная пауза составляет одну минуту для `429` и три дня для `418`. Пауза хранится в памяти процесса. Один успешный опрос создаёт одну запись, а одинаковые цены из двух отдельных опросов считаются отдельными наблюдениями.

## Тесты

```bash
./gradlew clean build
```

Для интеграционных тестов нужен запущенный Docker. Testcontainers поднимает отдельный PostgreSQL и применяет те же миграции Flyway. Тесты используют подставные ответы Binance и проверяют в том числе сохранение, расчёты, пагинацию, REST и восстановление опроса после ошибки.

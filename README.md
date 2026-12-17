# Интернет-магазин — ЛР №8

Автоматизированное развертывание Java-приложения через Jenkins (вариант 12).
Java 21, Maven, Windows PowerShell, существующие инструменты Jenkins `jdk21` и `maven`.

## Сборка и запуск

```powershell
mvn clean verify checkstyle:check
java "-Dapp.smoke=true" "-Dapp.config=config/dev.properties" -jar target/online-store-1.0-SNAPSHOT.jar
java "-Dapp.smoke=true" "-Dapp.config=config/test.properties" -jar target/online-store-1.0-SNAPSHOT.jar
```

JAR содержит зависимости и `Main-Class: shop.Main`. Внешняя конфигурация передается
через `app.config`; менять ее можно без пересборки JAR.

| Окружение | Минимальная сумма заказа | Максимальное количество товаров |
| --- | ---: | ---: |
| dev | 100 | 5 |
| test | 500 | 2 |

Smoke-сценарий проверяет расчет стоимости, отказ при недостаточной сумме и
превышении количества. При успехе печатает `SMOKE_OK environment=...` и завершается
с кодом 0. Неожиданный результат дает ненулевой код. В режиме smoke сервер метрик
не запускается. Обычный запуск без `app.smoke` сохраняет демонстрацию с метриками
из предыдущих лабораторных работ.

## Jenkins

Создать отдельную Pipeline Job `online-store-lab8`: Pipeline script from SCM,
Git URL нового репозитория, ветка с лабораторной работой, Script Path `Jenkinsfile`.
Сохранить настроенные инструменты `jdk21`, `maven` и credential
`shop-secret-token` типа Secret text из предыдущей лабораторной.

Pipeline выполняет Checkout, Build, Static Analysis, Test, Package, Check Secret,
Check JAR, Backup, Deploy, Run and Verify. Ошибки предыдущих этапов блокируют
развертывание. JUnit-отчеты публикуются, JAR сохраняется как артефакт с fingerprint.

Каталог развертывания:
`C:/ProgramData/Jenkins/deployments/online-store-lab8/<dev или test>/`.
Он расположен вне Jenkins workspace. Jenkins должен иметь право записи в него.
`current/` содержит `application.jar`, `config/` и логи проверки.
Файл `current/status.txt` принимает значение `verified` только после успешной
проверки. Непроверенная первая попытка не используется как резервная версия.
`backup-<идентификатор>/` содержит предыдущий JAR и обе конфигурации;
`previous.txt` указывает резервную копию для текущей попытки обновления.
Одновременные сборки одной Job запрещены. Не направлять разные Job в тот же каталог.
Jenkins опрашивает Git раз в две минуты и запускает Pipeline при изменениях в main.
Для публичного репозитория Git credentials не требуются.

Скрипт `scripts/deploy.ps1` копирует уже собранный JAR, отдельно доставляет
конфигурации и запускает конечный сценарий с таймаутом 30 секунд. При ошибке
копирования или запуска восстанавливает JAR и конфигурации из резервной копии
и повторяет smoke-проверку. Даже успешный rollback оставляет сборку неуспешной.
При первом развертывании предыдущей версии нет; ошибочная попытка фиксируется
как неуспешная, восстановление невозможно. Резервные копии сохраняются для защиты
лабораторной; автоматическая очистка не выполняется.

## Демонстрация для защиты

1. Выполнить успешную сборку с `ENVIRONMENT=dev`, затем с `test`.
2. В Console Output показать `ORDER_TOTAL`, два `EXPECTED_REJECTION` и `SMOKE_OK`.
3. Показать JAR, конфигурации и логи в `current`, а также fingerprint артефакта.
4. Изменить сообщение/сценарий в коде, сделать commit и push, выполнить обновление.
5. После успешного развертывания повторить сборку для того же окружения с
   `SIMULATE_RUN_FAILURE=true`. Ожидается FAILURE и `ROLLBACK_OK`; хеш JAR и
   конфигурации должны совпасть с резервной копией. Затем выключить параметр.
6. Для демонстрации блокировки Deploy добавить заведомо падающий тест во временную
   ветку, запустить Job для этой ветки, показать пропуск Backup/Deploy и неизменный
   хеш `current/application.jar`. Вернуть Job на рабочую ветку.

Prometheus и Grafana из предыдущей лабораторной не требуются для конечного
smoke-сценария. Их можно использовать при обычном запуске приложения.

## Выполненные проверки

Выполнены 10 JUnit-тестов без ошибок, запуск упакованного JAR с dev/test,
копирование в отдельный каталог, намеренная ошибка запуска и восстановление с
повторной smoke-проверкой. Полная локальная команда `mvn clean verify checkstyle:check`
завершилась успешно: 10 тестов, 0 нарушений Checkstyle.

Проект опубликован: https://github.com/zhenyakh5/online-store-lab8.
Job: http://localhost:8080/job/online-store-lab8/.

| Сборка Jenkins | Проверка | Результат |
| --- | --- | --- |
| [№4](http://localhost:8080/job/online-store-lab8/4/console) | Полный Pipeline, dev | SUCCESS, SMOKE_OK |
| [№5](http://localhost:8080/job/online-store-lab8/5/console) | Полный Pipeline, test | SUCCESS, SMOKE_OK |
| [№6](http://localhost:8080/job/online-store-lab8/6/console) | Новая версия JAR, намеренная ошибка запуска | FAILURE, ROLLBACK_OK |
| [№7](http://localhost:8080/job/online-store-lab8/7/console) | Намеренно падающий JUnit-тест | FAILURE, Backup/Deploy пропущены, хеш размещенного JAR не изменился |
| [№8](http://localhost:8080/job/online-store-lab8/8/console) | Итоговая рабочая версия main, dev | SUCCESS, 10 тестов, 0 нарушений Checkstyle, SMOKE_OK |

При проверке №6 новый JAR имел SHA-256
`287F3A8430D93AB1B5753228498DA6598482A08502DE4BAA07BE3A78578C931C`.
После rollback восстановлен SHA-256
`504A29775DFDA6C5B4E8F926685ACEEF617E3D9B630D2A0BC606AAD057DBFB00`,
совпадающий с успешной сборкой №4. Восстановлены также обе конфигурации,
повторный smoke завершился успешно. FAILURE у учебных негативных проверок ожидаем.

Ветка `codex/lab8-failing-test-demo` содержит намеренно неверное ожидание суммы
заказа (501 вместо 500) для воспроизведения блокировки Deploy. Основная ветка
`main` содержит рабочий проект.

В этой локальной копии новый GitHub подключен как remote `lab8`; для отправки
из рабочей ветки используется `git push lab8 HEAD:main`. Remote `origin`
сохранен как ссылка на репозиторий предыдущих лабораторных.

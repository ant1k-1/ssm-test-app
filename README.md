# Тестовое задание

Микросервис «ядро оценки возможности выдачи кредитного продукта» на Spring Boot + Spring StateMachine (Java 21, Gradle).

---

## Кратко о проекте
- Java 21, Gradle.
- Spring Boot + Spring StateMachine.
- **База данных:** embedded H2 (используется как runtime DB для разработки и тестов).
- Асинхронный запуск State Machine: SM запускается в отдельном потоке.
- Логика продукта **creditCard** реализована в отдельном адаптере.
- Конфиг State Machine удобно и быстро расширяется для добавления новых продуктов.
- Обработка ошибок: валидация входных данных, DATA_ERROR, RESULT_ERROR, самовосстановление через scheduler - сценарии АС-1, АС-2, АС-3.

---

## Сборка и запуск

### 1. Сборка
```bash
./gradlew clean build
```

### 2. Запуск приложения локально
```bash
./gradlew bootRun
```

### 3. Запуск тестов
```bash
./gradlew test
```

---

## Тестирование
В проекте присутствуют:
- Unit-тесты (`app.impl.*`) — Mockito, Awaitility.
- Интеграционные тесты StateMachine.
- Интеграционные тесты контроллера.
- WireMock используется для мокирования внешних HTTP-интеграций в интеграционных тестах.

---

## Тестовое покрытие
- Интеграционные тесты SM — happy-path, error-path и recovery-сценарии (всего 9): `CreditCardStateMachineIntegrationTest`
- Интеграционные тесты контроллера (`RequestPrivateControllerIntegrationTest`) — валидация входа, обработка ошибок и успешный приём запроса.
- Unit-тесты на классы в пакете `app.impl`:
    - Actions: 
      - `CreditCardBkiCheckActionTest`
      - `CreditCardCalculateLimitActionTest`
      - `CreditCardCollectDataActionTest`
      - `CreditCardMakeDecisionActionTest`
      - `CreditCardSendResultActionTest`
      - `RoutActionTest`
    - Сервисы и планировщик (`DealServiceImplTest`, `DealRecoverySchedulerTest`).
    - Use-case для старта SM (`StartNewDealMachineUseCaseTest`).

---

## Как добавить новый продукт в StateMachine

1. **Создать состояния/события продукта**
    - Enum состояний: реализует `DealState`.
    - Enum событий: реализует `DealEvent`.

2. **Реализовать адаптер продукта (интерфейс `DealStateMachine`)**
    - Реализует конфигурацию SM (states, transitions).

3. **Реализовать actions для продукта (интерфейс `Action<DealState, DealEvent>`)**
    - Реализует конфигурацию SM (states, transitions).

4. **Подключить adapter в главный конфиг**
    - Главный конфиг собирает список всех `DealStateMachine` и конфигурирует их.

5. **Добавить routing в `RoutAction`**
    - По `dealType` выбирается продукт и стартуется соответствующее событие.

> Такой подход позволяет добавлять новые продукты без изменения core-логики, отдельно конфигурируя SM для каждого продукта.

## Зависимости (ключевые)
- spring-boot-starter-data-jpa
- spring-boot-starter-web
- spring-statemachine-starter:4.0.1
- spring-boot-starter-webflux
- spring-boot-starter-validation
- mapstruct:1.6.3
- lombok
- h2
- spring-boot-starter-test
- wiremock-spring-boot:3.10.6
- spring-statemachine-test:4.0.1
- awaitility:4.2.1




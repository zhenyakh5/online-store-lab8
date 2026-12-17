package shop;

import shop.model.Customer;
import shop.model.Product;
import shop.repository.InMemoryProductRepository;
import shop.repository.ProductRepository;
import shop.service.OrderService;

public class Main {
    public static void main(String[] args) throws Exception {
        String configPath = System.getProperty("app.config", "config/dev.properties");
        System.out.println("Загрузка конфигурации из: " + configPath);

        ApplicationConfig config = new ApplicationConfig(configPath);
        System.out.println("MIN_ORDER_TOTAL=" + config.getMinOrderTotal());
        System.out.println("Окружение: " + config.getEnvironment());
        System.out.println("Лимит товаров в заказе: " + config.getMaxOrderQuantity());

        if (Boolean.getBoolean("app.smoke")) {
            SmokeScenario.run(config);
            return;
        }
        MetricsServer.start();

        ProductRepository repo = new InMemoryProductRepository();
        repo.save(new Product(1, "Ноутбук", 2500.0, 10));
        Customer customer = new Customer(1, "Анна");
        
        OrderService orderService = new OrderService(repo, config);

        // Пробуем заказать 3 штуки. В dev (лимит 5) - успешно. В test (лимит 2) - ошибка.
        try {
            orderService.createOrder(1, customer, 1, 3);
            System.out.println("Успешно заказано 3 шт.");
        } catch (IllegalArgumentException e) {
            System.out.println("Ожидаемая ошибка: " + e.getMessage());
        }
    }
}

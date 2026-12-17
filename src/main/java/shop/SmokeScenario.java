package shop;

import shop.model.Customer;
import shop.model.Order;
import shop.model.Product;
import shop.repository.InMemoryProductRepository;
import shop.repository.ProductRepository;
import shop.service.OrderService;

/** Finite deployment check: any unexpected result terminates Java with a nonzero exit code. */
public final class SmokeScenario {
    private SmokeScenario() {
    }

    public static void run(ApplicationConfig config) {
        if (config.getMinOrderTotal() <= 0) {
            throw new IllegalStateException("Smoke scenario requires a positive min.order.total");
        }
        ProductRepository repo = new InMemoryProductRepository();
        double price = config.getMinOrderTotal() + 100;
        Product product = new Product(1, "Smoke product", price, Integer.MAX_VALUE);
        repo.save(product);
        repo.save(new Product(2, "Below minimum", config.getMinOrderTotal() / 2, 10));
        Customer customer = new Customer(1, "Smoke customer");
        OrderService service = new OrderService(repo, config);
        Order order = service.createOrder(1, customer, 1, 1);
        if (Double.compare(order.getTotalPrice(), price) != 0) {
            throw new IllegalStateException("Incorrect order total");
        }
        System.out.println("ORDER_TOTAL=" + order.getTotalPrice());
        expectRejection(() -> service.createOrder(2, customer, 2, 1));
        if (config.getMaxOrderQuantity() == Integer.MAX_VALUE) {
            throw new IllegalStateException("Quantity limit cannot be tested at Integer.MAX_VALUE");
        }
        expectRejection(() -> service.createOrder(3, customer, 1, config.getMaxOrderQuantity() + 1));
        System.out.println("ORDER_REJECTIONS_VERIFIED=2");
        System.out.println("SMOKE_OK environment=" + config.getEnvironment()
                + " min=" + config.getMinOrderTotal() + " max=" + config.getMaxOrderQuantity());
    }

    private static void expectRejection(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            System.out.println("EXPECTED_REJECTION=" + expected.getMessage());
            return;
        }
        throw new IllegalStateException("Invalid order was accepted");
    }
}

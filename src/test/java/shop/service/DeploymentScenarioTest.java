package shop.service;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import shop.ApplicationConfig;
import shop.SmokeScenario;
import shop.model.Customer;
import shop.model.Product;
import shop.repository.InMemoryProductRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DeploymentScenarioTest {
    @Test
    void smokeBothEnvironments() {
        SmokeScenario.run(new ApplicationConfig("config/dev.properties"));
        SmokeScenario.run(new ApplicationConfig("config/test.properties"));
    }

    @Test
    void minimumBoundaryAndRejectedOrderPreserveStock() {
        ApplicationConfig config = new ApplicationConfig("config/test.properties");
        InMemoryProductRepository repo = new InMemoryProductRepository();
        Product product = new Product(1, "Product", 250, 10);
        repo.save(product);
        OrderService service = new OrderService(repo, config);
        Customer customer = new Customer(1, "Customer");
        assertThrows(IllegalArgumentException.class, () -> service.createOrder(1, customer, 1, 1));
        assertEquals(10, product.getStockQuantity());
        assertEquals(500, service.createOrder(2, customer, 1, 2).getTotalPrice());
        assertEquals(8, product.getStockQuantity());
    }

    @Test
    void rejectsInvalidMinimum() {
        for (String value : new String[] {"NaN", "Infinity", "-1", "abc"}) {
            Properties properties = new Properties();
            properties.setProperty("app.environment", "test");
            properties.setProperty("max.order.quantity", "2");
            properties.setProperty("min.order.total", value);
            assertThrows(IllegalArgumentException.class, () -> new ApplicationConfig(properties));
        }
    }
}

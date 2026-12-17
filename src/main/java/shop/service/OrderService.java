package shop.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import shop.ApplicationConfig;
import shop.model.Customer;
import shop.model.Order;
import shop.model.Product;
import shop.repository.ProductRepository;

public class OrderService {

    private static final Logger LOG = LoggerFactory.getLogger(OrderService.class);

    private final ProductRepository productRepository;
    private final ApplicationConfig config;
    
    private final Counter totalOrders;
    private final Counter successOrders;
    private final Counter errorOrders;

    public OrderService(ProductRepository productRepository, ApplicationConfig config) {
        this(productRepository, config, Metrics.globalRegistry);
    }

    public OrderService(ProductRepository productRepository, ApplicationConfig config, MeterRegistry registry) {
        this.productRepository = productRepository;
        this.config = config;
        
        this.totalOrders = Counter.builder("shop_orders_total").register(registry);
        this.successOrders = Counter.builder("shop_orders_success_total").register(registry);
        this.errorOrders = Counter.builder("shop_orders_error_total").register(registry);
    }

    public Order createOrder(int orderId, Customer customer, int productId, int quantity) {
        totalOrders.increment();
        
        LOG.info("Получен запрос на оформление заказа: orderId={}, customerId={}", 
                orderId, customer.getId());

        try {
            Product product = productRepository.findById(productId);
            if (product == null) {
                LOG.error("Ошибка обработки товара: товар с productId={} не найден", productId);
                throw new IllegalArgumentException("Товар не найден");
            }

            // ПРОВЕРКА ИЗ КОНФИГА
            if (quantity > config.getMaxOrderQuantity()) {
                LOG.warn("A lot of items. Limit: {}, Requested: {}", 
                        config.getMaxOrderQuantity(), quantity);
                throw new IllegalArgumentException(
                        "Items in orders more than limit " + config.getMaxOrderQuantity());
            }

            if (quantity <= 0) {
                LOG.warn("Некорректная операция: запрошено quantity={}", quantity);
                throw new IllegalArgumentException("Кол-во товара должно быть больше нуля.");
            }

            if (product.getStockQuantity() < quantity) {
                LOG.warn("The are no items: доступно={}, запрошено={}", 
                        product.getStockQuantity(), quantity);
                throw new IllegalArgumentException("The are no items.");
            }

            if (product.getPrice() * quantity < config.getMinOrderTotal()) {
                throw new IllegalArgumentException("Order total is below minimum " + config.getMinOrderTotal());
            }
            product.setStockQuantity(product.getStockQuantity() - quantity);
            successOrders.increment();
            LOG.info("Order created : orderId={}", orderId);
            return new Order(orderId, customer, product, quantity);
            
        } catch (IllegalArgumentException e) {
            errorOrders.increment();
            throw e;
        }
    }
}

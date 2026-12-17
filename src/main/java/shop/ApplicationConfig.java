package shop;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class ApplicationConfig {

    private String environment;
    private int maxOrderQuantity;
    private double minOrderTotal;

    // Конструктор для загрузки из файла
    public ApplicationConfig(String configPath) {
        Properties properties = new Properties();
        try (InputStream input = new FileInputStream(configPath)) {
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalArgumentException("Не удалось загрузить файл конфигурации: " + configPath, e);
        }
        init(properties);
    }

    // Конструктор для тестов (принимает готовые настройки)
    public ApplicationConfig(Properties properties) {
        init(properties);
    }

    private void init(Properties properties) {
        try {
            minOrderTotal = Double.parseDouble(properties.getProperty("min.order.total", "0"));
            if (!Double.isFinite(minOrderTotal) || minOrderTotal < 0) {
                throw new IllegalArgumentException("min.order.total must be finite and non-negative");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("min.order.total must be a number", e);
        }
        this.environment = properties.getProperty("app.environment");
        if (environment == null || environment.trim().isEmpty()) {
            throw new IllegalArgumentException("Ошибка конфигурации: отсутствует параметр 'app.environment'");
        }

        String maxOrderStr = properties.getProperty("max.order.quantity");
        if (maxOrderStr == null) {
            throw new IllegalArgumentException("Ошибка конфигурации: отсутствует параметр 'max.order.quantity'");
        }

        try {
            this.maxOrderQuantity = Integer.parseInt(maxOrderStr);
            if (maxOrderQuantity <= 0) {
                throw new IllegalArgumentException("Параметр 'max.order.quantity' должен быть больше нуля");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Ошибка конфигурации: 'max.order.quantity' должен быть числом");
        }
    }

    public String getEnvironment() {
        return environment;
    }

    public int getMaxOrderQuantity() {
        return maxOrderQuantity;
    }

    public double getMinOrderTotal() {
        return minOrderTotal;
    }
}

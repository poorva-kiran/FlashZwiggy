import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FoodServer {
    private static final int PORT = 8080;
    private static final List<FoodItem> MENU = new ArrayList<>();
    private static final Path ORDER_FILE = Path.of("data", "orders.txt");

    public static void main(String[] args) throws Exception {
        seedMenu();
        Files.createDirectories(ORDER_FILE.getParent());

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/menu", exchange -> {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 204, "");
            } else if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                StringBuilder json = new StringBuilder("[");
                for (int i = 0; i < MENU.size(); i++) {
                    if (i > 0) json.append(",");
                    json.append(MENU.get(i).toJson());
                }
                json.append("]");
                sendJson(exchange, 200, json.toString());
            } else {
                sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            }
        });

        server.createContext("/api/order", exchange -> {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 204, "");
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            try {
                Map<String, String> form = readForm(exchange);
                String name = form.getOrDefault("name", "").trim();
                String phone = form.getOrDefault("phone", "").trim();
                boolean premium = "true".equalsIgnoreCase(form.getOrDefault("premium", "false"));
                if (name.isEmpty() || phone.isEmpty()) {
                    sendJson(exchange, 400, "{\"error\":\"Please enter your name and phone number.\"}");
                    return;
                }

                Customer customer = premium
                        ? new PremiumCustomer(name, phone)
                        : new Customer(name, phone);
                Order order = new Order(customer);
                int itemCount = 0;
                for (FoodItem item : MENU) {
                    int quantity = parseInt(form.get("qty_" + item.getId()));
                    if (quantity > 0) {
                        order.addItem(item, quantity);
                        itemCount += quantity;
                    }
                }
                if (itemCount == 0) {
                    sendJson(exchange, 400, "{\"error\":\"Your cart is empty. Add at least one item.\"}");
                    return;
                }

                String receipt = order.makeReceipt();
                Files.writeString(ORDER_FILE, receipt + System.lineSeparator() + "=============================="
                        + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);

                String response = "{\"success\":true,\"orderId\":" + order.getOrderId()
                        + ",\"total\":" + String.format(java.util.Locale.US, "%.2f", order.calculateTotal())
                        + ",\"receipt\":\"" + jsonEscape(receipt) + "\"}";
                sendJson(exchange, 200, response);
            } catch (Exception ex) {
                sendJson(exchange, 500, "{\"error\":\"Could not place the order. Please try again.\"}");
            }
        });

        server.createContext("/", exchange -> {
            addCors(exchange);
            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path)) path = "/index.html";
            Path file = Path.of("frontend", path.substring(1)).normalize();
            if (!file.startsWith(Path.of("frontend")) || !Files.exists(file) || Files.isDirectory(file)) {
                send(exchange, 404, "File not found");
                return;
            }
            String type = path.endsWith(".css") ? "text/css; charset=UTF-8"
                    : path.endsWith(".js") ? "application/javascript; charset=UTF-8"
                    : "text/html; charset=UTF-8";
            exchange.getResponseHeaders().set("Content-Type", type);
            byte[] bytes = Files.readAllBytes(file);
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });

        server.setExecutor(null);
        server.start();
        System.out.println("FlashZwiggy is running at http://localhost:" + PORT);
        System.out.println("Keep this terminal open while using the website.");
    }

    private static void seedMenu() {
        MENU.add(new FoodItem(1, "Classic Veg Burger", "Burgers", 129));
        MENU.add(new FoodItem(2, "Paneer Tikka Wrap", "Wraps", 159));
        MENU.add(new FoodItem(3, "Margherita Pizza", "Pizza", 249));
        MENU.add(new FoodItem(4, "Masala Fries", "Sides", 89));
        MENU.add(new FoodItem(5, "White Sauce Pasta", "Pasta", 199));
        MENU.add(new FoodItem(6, "Cold Coffee", "Drinks", 99));
    }

    private static Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> values = new LinkedHashMap<>();
        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            values.put(key, value);
        }
        return values;
    }

    private static int parseInt(String value) {
        try { return Integer.parseInt(value == null ? "0" : value); }
        catch (NumberFormatException ex) { return 0; }
    }

    private static String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "").replace("\n", "\\n");
    }

    private static void addCors(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        send(exchange, status, body);
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        if (status == 204) {
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
            return;
        }
        exchange.sendResponseHeaders(status, bytes.length);
        try (var out = exchange.getResponseBody()) { out.write(bytes); }
    }
}

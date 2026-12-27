import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class Order {
    private static int nextOrderId = 1001;

    private final int orderId;
    private final Customer customer;
    private final List<FoodItem> items = new ArrayList<>();
    private final List<Integer> quantities = new ArrayList<>();

    public Order(Customer customer) {
        this.orderId = nextOrderId++;
        this.customer = customer;
    }

    public void addItem(FoodItem item, int quantity) {
        if (item != null && quantity > 0) {
            items.add(item);
            quantities.add(quantity);
        }
    }

    public double calculateSubtotal() {
        double total = 0;
        for (int i = 0; i < items.size(); i++) {
            total += items.get(i).getPrice() * quantities.get(i);
        }
        return total;
    }

    // Overloaded method: calculate bill with the customer's discount.
    public double calculateTotal() {
        return calculateTotal(customer.getDiscountRate());
    }

    // Overloaded method: calculate bill using a supplied discount rate.
    public double calculateTotal(double discountRate) {
        double subtotal = calculateSubtotal();
        double discount = subtotal * discountRate;
        double deliveryFee = subtotal == 0 ? 0 : 30.0;
        return subtotal - discount + deliveryFee;
    }

    public double calculateDiscount() {
        return calculateSubtotal() * customer.getDiscountRate();
    }

    public String makeReceipt() {
        StringBuilder receipt = new StringBuilder();
        receipt.append("FLASHZWIGGY - ORDER RECEIPT\n");
        receipt.append("Order ID: ").append(orderId).append("\n");
        receipt.append("Customer: ").append(customer.getName()).append("\n");
        receipt.append("Phone: ").append(customer.getPhone()).append("\n");
        receipt.append("Customer type: ").append(customer.getCustomerType()).append("\n");
        receipt.append("--------------------------------\n");
        for (int i = 0; i < items.size(); i++) {
            FoodItem item = items.get(i);
            int quantity = quantities.get(i);
            receipt.append(item.getName()).append(" x ").append(quantity)
                   .append(" = Rs. ")
                   .append(String.format("%.2f", item.getPrice() * quantity))
                   .append("\n");
        }
        receipt.append("--------------------------------\n");
        receipt.append("Subtotal: Rs. ").append(String.format("%.2f", calculateSubtotal())).append("\n");
        receipt.append("Discount: Rs. ").append(String.format("%.2f", calculateDiscount())).append("\n");
        receipt.append("Delivery fee: Rs. ").append(items.isEmpty() ? "0.00" : "30.00").append("\n");
        receipt.append("TOTAL: Rs. ").append(String.format("%.2f", calculateTotal())).append("\n");
        receipt.append("Placed at: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"))).append("\n");
        return receipt.toString();
    }

    public int getOrderId() { return orderId; }
    public Customer getCustomer() { return customer; }
    public List<FoodItem> getItems() { return new ArrayList<>(items); }
    public List<Integer> getQuantities() { return new ArrayList<>(quantities); }
}

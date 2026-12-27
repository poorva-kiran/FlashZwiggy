public class PremiumCustomer extends Customer {
    private static final double PREMIUM_DISCOUNT = 0.10;

    public PremiumCustomer(String name, String phone) {
        super(name, phone);
    }

    @Override
    public double getDiscountRate() {
        return PREMIUM_DISCOUNT;
    }

    @Override
    public String getCustomerType() {
        return "Premium";
    }
}

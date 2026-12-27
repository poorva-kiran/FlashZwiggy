const money = value => "₹" + Number(value).toFixed(2);
const foodEmojis = { "Classic Veg Burger": "🍔", "Paneer Tikka Wrap": "🌯", "Margherita Pizza": "🍕", "Masala Fries": "🍟", "White Sauce Pasta": "🍝", "Cold Coffee": "🥤" };
const colourClasses = ["", "green", "yellow", "pink", "blue", "purple"];
let menu = [];
let cart = {};

async function loadMenu() {
  const grid = document.getElementById("menu-grid");
  try {
    const response = await fetch("/api/menu");
    if (!response.ok) throw new Error("Menu unavailable");
    menu = await response.json();
    renderMenu();
    renderCart();
  } catch (error) {
    grid.innerHTML = '<p class="loading">Could not connect to Java. Please start the server and refresh this page.</p>';
  }
}

function renderMenu() {
  const grid = document.getElementById("menu-grid");
  grid.innerHTML = menu.map((item, index) => `
    <article class="food-card">
      <div class="food-visual ${colourClasses[index % colourClasses.length]}">
        <span class="food-category">${escapeHtml(item.category)}</span>
        <span aria-hidden="true">${foodEmojis[item.name] || "🍽️"}</span>
      </div>
      <div class="food-details">
        <h3>${escapeHtml(item.name)}</h3>
        <p>Freshly prepared, just for you.</p>
        <div class="food-bottom"><span class="price">${money(item.price)}</span>
          <button class="add-button" onclick="changeQuantity(${item.id}, 1)">+ Add</button>
        </div>
      </div>
    </article>`).join("");
}

function changeQuantity(id, change) {
  const next = (cart[id] || 0) + change;
  if (next <= 0) delete cart[id];
  else cart[id] = Math.min(20, next);
  renderCart();
}

function renderCart() {
  const rows = Object.entries(cart);
  const count = rows.reduce((sum, [, qty]) => sum + qty, 0);
  document.getElementById("cart-count").textContent = count;
  document.getElementById("basket-count").textContent = `(${count} item${count === 1 ? "" : "s"})`;
  const cartBox = document.getElementById("cart-items");
  if (!rows.length) {
    cartBox.innerHTML = '<p class="empty-cart">Your basket is waiting for something delicious.</p>';
  } else {
    cartBox.innerHTML = rows.map(([id, qty]) => {
      const item = menu.find(food => food.id === Number(id));
      if (!item) return "";
      return `<div class="cart-row">
        <span class="cart-emoji">${foodEmojis[item.name] || "🍽️"}</span>
        <div class="cart-info"><strong>${escapeHtml(item.name)}</strong><small>${money(item.price)} each</small></div>
        <div class="quantity-control">
          <button type="button" aria-label="Decrease ${escapeHtml(item.name)}" onclick="changeQuantity(${item.id}, -1)">−</button>
          <span>${qty}</span>
          <button type="button" aria-label="Increase ${escapeHtml(item.name)}" onclick="changeQuantity(${item.id}, 1)">+</button>
        </div></div>`;
    }).join("");
  }
  const subtotal = rows.reduce((sum, [id, qty]) => {
    const item = menu.find(food => food.id === Number(id));
    return sum + (item ? item.price * qty : 0);
  }, 0);
  const discount = document.getElementById("premium").checked ? subtotal * 0.10 : 0;
  const delivery = subtotal > 0 ? 30 : 0;
  document.getElementById("subtotal").textContent = money(subtotal);
  document.getElementById("discount").textContent = "−" + money(discount);
  document.getElementById("delivery").textContent = money(delivery);
  document.getElementById("total").textContent = money(subtotal - discount + delivery);
}

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, ch => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  }[ch]));
}

document.getElementById("premium").addEventListener("change", renderCart);

document.getElementById("checkout-form").addEventListener("submit", async event => {
  event.preventDefault();
  const message = document.getElementById("message");
  message.className = "";
  message.textContent = "";
  if (!Object.keys(cart).length) {
    message.className = "message-error";
    message.textContent = "Please add at least one food item before placing your order.";
    return;
  }

  const form = new URLSearchParams();
  form.set("name", document.getElementById("customer-name").value.trim());
  form.set("phone", document.getElementById("customer-phone").value.trim());
  form.set("premium", String(document.getElementById("premium").checked));
  Object.entries(cart).forEach(([id, qty]) => form.set(`qty_${id}`, String(qty)));

  const submit = event.submitter;
  submit.disabled = true;
  submit.textContent = "Placing your order…";
  try {
    const response = await fetch("/api/order", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
      body: form.toString()
    });
    const result = await response.json();
    if (!response.ok || !result.success) throw new Error(result.error || "Order could not be placed.");
    message.className = "message-success";
    message.textContent = `Order placed successfully! 🎉\nOrder ID: ${result.orderId}\nTotal: ${money(result.total)}\n\n${result.receipt}`;
    cart = {};
    renderCart();
  } catch (error) {
    message.className = "message-error";
    message.textContent = error.message || "Could not connect to the Java server.";
  } finally {
    submit.disabled = false;
    submit.innerHTML = 'Place my order <span>→</span>';
  }
});

loadMenu();

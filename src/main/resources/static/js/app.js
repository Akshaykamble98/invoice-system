// Invoice System - Frontend JS

document.addEventListener('DOMContentLoaded', function () {

  // Auto-dismiss alerts after 5 seconds
  document.querySelectorAll('.alert').forEach(function (alert) {
    setTimeout(function () {
      alert.style.transition = 'opacity 0.5s';
      alert.style.opacity = '0';
      setTimeout(() => alert.remove(), 500);
    }, 5000);
  });

  // Invoice Create Form - Dynamic line items
  initLineItemsForm();

  // Confirm dialogs are handled inline with onclick
});

function initLineItemsForm() {
  const addItemBtn = document.getElementById('add-item-btn');
  if (!addItemBtn) return;

  addItemBtn.addEventListener('click', addLineItem);
  document.getElementById('items-container').addEventListener('input', recalculateTotals);
  document.getElementById('items-container').addEventListener('click', function (e) {
    if (e.target.classList.contains('remove-item')) {
      const row = e.target.closest('.item-row');
      if (document.querySelectorAll('.item-row').length > 1) {
        row.remove();
        recalculateTotals();
        reindexItems();
      }
    }
  });
}

let itemIndex = 1;

function addLineItem() {
  const container = document.getElementById('items-container');
  const row = document.createElement('div');
  row.className = 'item-row';
  row.innerHTML = `
    <div class="item-grid">
      <input type="text" name="items[${itemIndex}].description" placeholder="Description" class="form-control" required/>
      <input type="number" name="items[${itemIndex}].quantity" placeholder="Qty" class="form-control item-qty" step="0.01" min="0.01" required/>
      <input type="number" name="items[${itemIndex}].unitPrice" placeholder="Unit Price" class="form-control item-price" step="0.01" min="0.01" required/>
      <div class="item-total">$0.00</div>
      <button type="button" class="btn btn-xs btn-danger remove-item">✕</button>
    </div>
  `;
  container.appendChild(row);
  itemIndex++;
}

function recalculateTotals() {
  let subtotal = 0;
  document.querySelectorAll('.item-row').forEach(function (row) {
    const qty   = parseFloat(row.querySelector('.item-qty')?.value) || 0;
    const price = parseFloat(row.querySelector('.item-price')?.value) || 0;
    const lineTotal = qty * price;
    const totalEl = row.querySelector('.item-total');
    if (totalEl) totalEl.textContent = '$' + lineTotal.toFixed(2);
    subtotal += lineTotal;
  });

  const taxRate = parseFloat(document.getElementById('tax-rate')?.value) || 0;
  const discount = parseFloat(document.getElementById('discount')?.value) || 0;
  const tax = subtotal * taxRate / 100;
  const total = subtotal + tax - discount;

  const el = (id) => document.getElementById(id);
  if (el('subtotal-display')) el('subtotal-display').textContent = '$' + subtotal.toFixed(2);
  if (el('tax-display'))      el('tax-display').textContent      = '$' + tax.toFixed(2);
  if (el('total-display'))    el('total-display').textContent    = '$' + total.toFixed(2);
}

function reindexItems() {
  document.querySelectorAll('.item-row').forEach(function (row, idx) {
    row.querySelectorAll('[name]').forEach(function (el) {
      el.name = el.name.replace(/items\[\d+\]/, `items[${idx}]`);
    });
  });
}

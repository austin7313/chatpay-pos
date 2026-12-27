# ChatPay POS for the SUNMI V2: what it is, how it works, what is left

## Files
New
- dashboard/pos.php                 the terminal screen (one page, vanilla JS, no libraries)
- api/pos/_boot.php, feed.php       session guard; data for Home, Sales, Orders, Inventory, Customers
- api/pos/pay_status.php            "is this order really paid?" for the payment screen
- api/pos/receipt.php               receipt as lines + ESC/POS bytes; logs print results
- services/ReceiptData.php          the one receipt layout (58 mm, 32 columns; 80 mm = 48)
- brand/app/pos.json                PWA manifest (fullscreen, portrait)
- android/                          source of the terminal app (SUNMI printer bridge). Not compiled here.
Edited (small)
- dashboard/index.php               sends a device that opened the POS to the POS; ?desktop=1 returns to the dashboard
- dashboard/till_sw.js              the POS page is kept for offline start, like the Till
- brand/app/install.js              a SUNMI terminal (model V2 via client hints, or the terminal app) opens the POS from the main page
Unchanged: every desktop page, the Till, orders, stock, reports, the payment engine, receipt_print.php.

## Payment flow
amount -> M-PESA number -> STK push -> waiting -> confirmed -> receipt
- The order is made with api/orders/save.php, the prompt with api/orders/request_payment.php (same till-shift,
  price and stock rules as the Till; nothing re-implemented).
- "Payment confirmed" appears only when api/pos/pay_status.php reports the order completed, which only Safaricom's
  callback (stk_callback.php / c2b.php), or a cash sale, can set. A sent prompt is never shown as paid.
- Failed prompts show the reason (cancelled, wrong PIN, insufficient funds, timed out).
- Limitation (existing, not new): phone prompts only work for businesses whose Paybill is ChatPay's own shortcode
  (MPESA_SHORTCODE). Everyone else gets "Ask the customer to pay Paybill X, account Y, amount Z" and the screen turns
  green when the real payment confirmation arrives.

## Printing
| Mode | Detected how | Auto-print | Status shown |
| --- | --- | --- | --- |
| SUNMI built-in (terminal app) | app reports state through window.ChatPayTerminal | yes | real: ready / no paper / hot / cover open |
| RawBT app | cannot be detected from a web page | no (hands over, unconfirmed) | amber "RawBT" |
| Browser print | n/a | no (print screen each time) | amber "Browser" |
| Off | | | |
The header chip is green only for the built-in printer when the app says it is ready.

## Remaining before this is fully live
1. Build, sign and install the Android terminal app on a real V2 (android/README.md); confirm the SUNMI SDK version and
   method names; print a test receipt (Printer > Test print).
2. Confirm the V2 reports its model through client hints (Chrome 119) so the main page auto-opens the POS; the terminal
   app does not depend on that. Otherwise open /dashboard/pos.php once.
3. Test one real STK push + receipt on the terminal with the live Paybill.
4. If RawBT is wanted instead of the app: install and set it as the default printer, and check its link format.

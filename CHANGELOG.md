# Changelog

## 0.1.0 — unreleased

- `MerchantUrl.cancel` is optional and defaults to `failure`, as in the merchant API and the iOS and
  Flutter SDKs. A cancellation that returns on the failure URL is reported as `Cancelled` from
  `status=cancelled`; passing `cancel` behaves as before.
- `QasimhaCheckout.start` and `QasimhaCheckoutContract` present a hosted checkout `paymentUrl`
  in a Custom Tab (default) or a hardened WebView and report `Success`, `Failure` or `Cancelled`
  from the merchant return URLs.
- Return detection by prefix match on scheme, host and path of the three `merchantUrl` values;
  `orderId`, `orderReferenceId` and `status` parsed from the query.
- `QasimhaReturnActivity` for custom-scheme returns (`${qasimhaReturnScheme}://qasimha/...`) and
  `QasimhaCheckout.handleReturn(uri)` for `https` App Links.
- `QasimhaPromoView`: instalment summary from `GET /api/v1/widget/plans`, riyal symbol left of
  the number, fails closed.
- Consumer ProGuard rules; the only permission is `INTERNET`.

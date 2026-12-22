-- Sample catalog. Each product exercises one path of the purchase flow.
-- Product names are customer-facing data, so they stay in Portuguese (Brazilian store).
--   SKU-COFFEE-MAKER (R$ 450)          -> below the approval limit: confirmed right away
--   SKU-TV           (R$ 3,200)        -> above R$ 1,000: waits for human approval
--   SKU-LAPTOP       (R$ 7,500)        -> above the fake card limit: payment declined (compensation)
--   SKU-BOOK         (R$ 80, 1 unit)   -> to test insufficient stock

INSERT INTO product (id, name, price, available_quantity, version) VALUES ('SKU-COFFEE-MAKER', 'Cafeteira elétrica', 450.00,  50, 0);
INSERT INTO product (id, name, price, available_quantity, version) VALUES ('SKU-TV',           'Smart TV 55"',      3200.00, 20, 0);
INSERT INTO product (id, name, price, available_quantity, version) VALUES ('SKU-LAPTOP',       'Notebook',          7500.00, 10, 0);
INSERT INTO product (id, name, price, available_quantity, version) VALUES ('SKU-BOOK',         'Livro de DDD',        80.00,  1, 0);

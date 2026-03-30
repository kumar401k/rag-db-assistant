-- ─────────────────────────────────────────────────────────────────────────────
-- Sample E-Commerce Database for RAG SQL Assistant
-- Tables: customers, products, categories, orders, order_items
-- ─────────────────────────────────────────────────────────────────────────────

-- Categories
INSERT INTO categories (id, name, description) VALUES
(1, 'Electronics',   'Electronic devices and gadgets'),
(2, 'Clothing',      'Apparel and fashion'),
(3, 'Books',         'Books and literature'),
(4, 'Home & Kitchen','Home appliances and kitchenware'),
(5, 'Sports',        'Sports and outdoor equipment');

-- Products
INSERT INTO products (id, name, category_id, price, stock_quantity, brand) VALUES
(1,  'Laptop Pro 15',        1, 1299.99, 45,  'TechBrand'),
(2,  'Wireless Headphones',  1,  199.99, 120, 'SoundMax'),
(3,  'Smartphone X12',       1,  899.99, 78,  'TechBrand'),
(4,  'USB-C Hub',            1,   49.99, 200, 'ConnectPro'),
(5,  'Running Shoes',        2,   89.99, 150, 'SpeedRun'),
(6,  'Winter Jacket',        2,  149.99, 60,  'WarmWear'),
(7,  'T-Shirt Pack (3)',     2,   29.99, 300, 'BasicWear'),
(8,  'Java Programming',     3,   49.99, 80,  'TechBooks'),
(9,  'Spring Boot in Action',3,   44.99, 55,  'TechBooks'),
(10, 'Design Patterns',      3,   39.99, 40,  'TechBooks'),
(11, 'Coffee Maker',         4,   79.99, 90,  'BrewMaster'),
(12, 'Air Fryer 5L',         4,   99.99, 65,  'CookEasy'),
(13, 'Yoga Mat',             5,   29.99, 180, 'FlexFit'),
(14, 'Dumbbells Set 20kg',   5,   69.99, 40,  'IronStrong'),
(15, 'Tennis Racket Pro',    5,  119.99, 35,  'CourtKing');

-- Customers
INSERT INTO customers (id, first_name, last_name, email, city, country, created_at) VALUES
(1,  'Alice',   'Johnson',  'alice@email.com',   'New York',    'USA',    '2023-01-15'),
(2,  'Bob',     'Smith',    'bob@email.com',     'London',      'UK',     '2023-02-20'),
(3,  'Carol',   'Williams', 'carol@email.com',   'Toronto',     'Canada', '2023-03-10'),
(4,  'David',   'Brown',    'david@email.com',   'Sydney',      'Australia','2023-04-05'),
(5,  'Emma',    'Davis',    'emma@email.com',    'Berlin',      'Germany','2023-05-18'),
(6,  'Frank',   'Miller',   'frank@email.com',   'Paris',       'France', '2023-06-22'),
(7,  'Grace',   'Wilson',   'grace@email.com',   'Tokyo',       'Japan',  '2023-07-14'),
(8,  'Henry',   'Moore',    'henry@email.com',   'Mumbai',      'India',  '2023-08-30'),
(9,  'Isabella','Taylor',   'isabella@email.com','New York',    'USA',    '2023-09-11'),
(10, 'James',   'Anderson', 'james@email.com',   'Chicago',     'USA',    '2023-10-25');

-- Orders
INSERT INTO orders (id, customer_id, order_date, status, total_amount, shipping_city) VALUES
(1,  1, '2024-01-10', 'DELIVERED', 1499.98, 'New York'),
(2,  2, '2024-01-15', 'DELIVERED',  199.99, 'London'),
(3,  3, '2024-02-01', 'SHIPPED',    939.98, 'Toronto'),
(4,  4, '2024-02-14', 'DELIVERED',  219.98, 'Sydney'),
(5,  5, '2024-03-05', 'PROCESSING', 149.99, 'Berlin'),
(6,  1, '2024-03-20', 'DELIVERED',   79.99, 'New York'),
(7,  6, '2024-04-02', 'DELIVERED',  169.98, 'Paris'),
(8,  7, '2024-04-18', 'SHIPPED',    899.99, 'Tokyo'),
(9,  8, '2024-05-07', 'DELIVERED',   99.99, 'Mumbai'),
(10, 9, '2024-05-22', 'PROCESSING', 344.97, 'New York'),
(11, 10,'2024-06-01', 'DELIVERED',  249.98, 'Chicago'),
(12, 2, '2024-06-15', 'DELIVERED',   44.99, 'London'),
(13, 3, '2024-07-04', 'SHIPPED',    199.99, 'Toronto'),
(14, 5, '2024-07-19', 'DELIVERED',  139.98, 'Berlin'),
(15, 1, '2024-08-10', 'DELIVERED',  269.97, 'New York');

-- Order Items
INSERT INTO order_items (id, order_id, product_id, quantity, unit_price) VALUES
(1,  1,  1, 1, 1299.99),
(2,  1,  2, 1,  199.99),
(3,  2,  2, 1,  199.99),
(4,  3,  3, 1,  899.99),
(5,  3,  4, 1,   49.99),
(6,  4,  5, 1,   89.99),
(7,  4, 11, 1,   79.99),
(8,  4,  7, 1,   29.99),
(9,  5,  6, 1,  149.99),
(10, 6, 11, 1,   79.99),
(11, 7,  8, 1,   49.99),
(12, 7, 13, 1,   29.99),
(13, 7,  9, 1,   44.99),
(14, 7, 10, 1,   39.99),
(15, 8,  3, 1,  899.99),
(16, 9, 12, 1,   99.99),
(17,10,  8, 1,   49.99),
(18,10,  9, 1,   44.99),
(19,10, 13, 2,   29.99),
(20,10, 14, 1,   69.99),
(21,11, 15, 1,  119.99),
(22,11,  5, 1,   89.99),
(23,11,  7, 1,   29.99),
(24,12,  9, 1,   44.99),
(25,13,  2, 1,  199.99),
(26,14, 13, 1,   29.99),
(27,14,  7, 1,   29.99),
(28,14,  5, 1,   89.99),
(29,15,  4, 2,   49.99),
(30,15,  8, 1,   49.99),
(31,15,  9, 1,   44.99),
(32,15, 13, 1,   29.99),
(33,15, 14, 1,   69.99);

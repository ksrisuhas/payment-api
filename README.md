# 💳 Payment Processing API

A backend application built using Spring Boot and MySQL that simulates real-world banking operations such as account management, fund transfer, and transaction tracking.

## 🚀 Features
- Create and manage user accounts
- Transfer money between accounts with validation
- Transaction history tracking
- Exception handling for robust API responses

## 🛠 Tech Stack
- Java
- Spring Boot
- MySQL
- JPA / Hibernate

## 📡 API Endpoints

### Accounts
- GET /accounts → Get all accounts
- POST /accounts → Create account
- GET /accounts/{id} → Get account by ID

### Transactions
- POST /accounts/transfer → Transfer money
- GET /accounts/transactions → View transaction history

## ⚙️ Setup Instructions
1. Clone the repo
2. Configure MySQL in application.properties
3. Run:
   mvnw.cmd spring-boot:run

## 📌 Future Improvements
- JWT Authentication
- Transaction filtering
- API validation

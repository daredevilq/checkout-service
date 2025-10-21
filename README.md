# Checkout Service 

## Table of Contents

-   [Technology](#technology)
-   [Production Considerations](#production-considerations)
-   [Architecture](#architecture)
-   [Getting Started](#getting-started)
-   [API Documentation](#api-documentation)
-   [Business Rules](#business-rules)
-   [Testing](#testing)
-   [Design Decisions](#design-decisions)
-   [Author](#author)

## Technology

-   **Java 17**
-   **Spring Boot**:
-   **Spring Web**: REST API support
-   **Lombok**: Reduces boilerplate code
-   **JUnit 5**: Testing framework
-   **MockMvc**: Integration testing for REST APIs
-   **Maven**: Build and dependency management`

## Production Considerations

### Current Architecture (In-Memory)

For the sake of this task, the implementation uses **in-memory storage** for simplicity.
Normally, I would use Docker to set up a relational database like Postgres and use JPA with a repository pattern
to communicate between the backend and the relational database. However, there was a requirement: "The output of this task should be a project with buildable production-ready
service that can be executed independently of the source code published on GitHub public repository", so I decided to create a simple application with in-memory state
that is initialized during the startup of the application.

## Architecture

### Key Components

#### 1. **CheckoutService** (`service/CheckoutService.java`)

Session management and orchestration service that:

-   Manages checkout sessions (create, scan, complete, delete)
-   Maintains product catalog and pricing rules
-   Delegates pricing calculations to PricingCalculationService
-   Thread-safe using ConcurrentHashMap for session management
-   Handles session lifecycle and state management

#### 2. **PricingCalculationService** (`service/PricingCalculationService.java`)

Dedicated pricing calculation service that:

-   Calculates item totals with multi-price discounts
-   Applies bundle discount rules
-   Builds receipt items with discount details
-   Computes final totals with all applicable discounts
-   Isolates complex pricing logic for maintainability

#### 3. **CheckoutController** (`controller/CheckoutController.java`)

REST API controller providing endpoints for:

-   Session management (create, get, delete)
-   Item scanning
-   Checkout completion
-   Product and pricing rule discovery
-   Active session monitoring

#### 4. **Domain Models** (`model/`)

-   **Product**: Represents items in the catalog
-   **PricingRule**: Multi-price discount rules
-   **BundleDiscount**: Bundle offer definitions

#### 5. **DTOs** (`dto/`)

-   **CheckoutSessionDto**: Current session state
-   **ReceiptDto**: Complete receipt information
-   **ReceiptItemDto**: Individual line items
-   **ScanItemRequest**: Scan operation payload

#### 6. **Configuration** (`config/CheckoutConfiguration.java`)

Initializes product catalog with pricing rules on startup

## Getting Started

### Prerequisites

-   Java 17
-   Maven 3.6 or higher

### Building the Project

```bash
# Go to project directory
cd checkout-service

# Build the project (Windows)
mvnw.cmd clean package

# Build the project (Linux/Mac)
./mvnw clean package
```

### Running the Application

```bash
# Run using Maven wrapper (Windows)
mvnw.cmd spring-boot:run

# Run using Maven wrapper (Linux/Mac)
./mvnw spring-boot:run

# Or run the JAR directly
java -jar target/checkout-service-0.0.1-SNAPSHOT.jar
```

The service will start on `http://localhost:8080`

### Running Tests

```bash
# Run all tests (Windows)
mvnw.cmd test

# Run all tests (Linux/Mac)
./mvnw test

# Run with coverage
mvnw.cmd test jacoco:report
```

## API Documentation

### Base URL

```
http://localhost:8080/api/checkout
```

### Endpoints

#### 1. Create Checkout Session

```http
POST /api/checkout/session
```

**Example Response:**

```json
{
    "checkoutId": "550e8400-e29b-41d4-a716-446655440000",
    "message": "Checkout session created successfully"
}
```

#### 2. Get Checkout Session

```http
GET /api/checkout/session/{checkoutId}
```

**Example Response:**

```json
{
    "checkoutId": "550e8400-e29b-41d4-a716-446655440000",
    "scannedItems": {
        "A": 2,
        "B": 1
    },
    "currentTotal": 85.0,
    "totalItems": 3
}
```

#### 3. Scan Item

```http
POST /api/checkout/session/{checkoutId}/scan
Content-Type: application/json

{
  "itemCode": "A"
}
```

**Example Response:**

```json
{
    "checkoutId": "550e8400-e29b-41d4-a716-446655440000",
    "scannedItems": {
        "A": 1
    },
    "currentTotal": 40.0,
    "totalItems": 1
}
```

#### 4. Complete Checkout

```http
POST /api/checkout/session/{checkoutId}/complete
```

**Example Response:**

```json
{
    "checkoutId": "550e8400-e29b-41d4-a716-446655440000",
    "timestamp": "2025-10-20T14:30:00",
    "items": [
        {
            "itemCode": "A",
            "itemName": "Product A",
            "quantity": 3,
            "unitPrice": 40,
            "totalPrice": 90.0,
            "discount": 30.0,
            "discountReason": "Buy 3 for 30"
        }
    ],
    "subtotal": 120.0,
    "totalDiscount": 30.0,
    "totalAmount": 90.0
}
```

#### 5. List Products

```http
GET /api/checkout/products
```

**Example Response:**

```json
[
    {
        "itemCode": "A",
        "name": "Product A",
        "normalPrice": 40
    },
    {
        "itemCode": "B",
        "name": "Product B",
        "normalPrice": 10
    }
]
```

#### 6. List Pricing Rules

```http
GET /api/checkout/pricing-rules
```

Retrieves all multi-buy discount rules (e.g., "Buy 3 A's for $90").

**Example Response:**

```json
[
    {
        "itemCode": "A",
        "requiredQuantity": 3,
        "specialPrice": 90
    },
    {
        "itemCode": "B",
        "requiredQuantity": 2,
        "specialPrice": 15
    }
]
```

#### 7. List Bundle Discounts

```http
GET /api/checkout/bundle-discounts
```

Retrieves all bundle discount offers (e.g., "Buy A with B, save $5").

**Example Response:**

```json
[
    {
        "itemCode1": "A",
        "itemCode2": "B",
        "discountAmount": 5,
        "description": "Buy A with B and save $5"
    }
]
```

#### 8. List Active Sessions

```http
GET /api/checkout/sessions
```

Retrieves all active checkout sessions with their current state. Useful for monitoring and administration.

**Example Response:**

```json
[
    {
        "checkoutId": "550e8400-e29b-41d4-a716-446655440000",
        "scannedItems": {
            "A": 2,
            "B": 1
        },
        "currentTotal": 85.0,
        "totalItems": 3
    },
    {
        "checkoutId": "660e8400-e29b-41d4-a716-446655440001",
        "scannedItems": {
            "C": 4
        },
        "currentTotal": 80.0,
        "totalItems": 4
    }
]
```

#### 9. Delete Session

```http
DELETE /api/checkout/session/{checkoutId}
```

**Example Response:**

```json
{
    "message": "Checkout session deleted successfully"
}
```

## Business Rules

### Product Catalog

| Item | Normal Price | Required Quantity | Special Price |
| ---- | ------------ | ----------------- | ------------- |
| A    | 40           | 3                 | 30 each       |
| B    | 10           | 2                 | 7.5 each      |
| C    | 30           | 4                 | 20 each       |
| D    | 25           | 2                 | 23.5 each     |

### Multi-Price Discounts

-   **Item A**: Buy 3 for 30 each (save 10 per item)

    -   Example: 3 items = 90 (instead of 120)
    -   Example: 5 items = 170 (3@30 + 2@40)

-   **Item B**: Buy 2 for 7.5 each (save 2.5 per item)

    -   Example: 2 items = 15 (instead of 20)

-   **Item C**: Buy 4 for 20 each (save 10 per item)

    -   Example: 4 items = 80 (instead of 120)

-   **Item D**: Buy 2 for 23.5 each (save 1.5 per item)
    -   Example: 2 items = 47 (instead of 50)

### Bundle Discounts

-   **A + B Bundle**: Buy item A with item B and save 5
    -   Example: 1A + 1B = 45 (40 + 10 - 5)
    -   Example: 2A + 2B = 90 (80 + 20 - 10)

_Note: Additional bundle discounts can be easily configured in `CheckoutConfiguration.java`_

## Testing

The project includes three levels of testing:

### 1. Unit Tests (`CheckoutServiceTest.java`)

-   Tests core business logic in isolation
-   Covers all discount calculations

### 2. Integration Tests (`CheckoutControllerIntegrationTest.java`)

-   Tests REST API endpoints with Spring context
-   Validates HTTP request/response handling
-   Tests error responses and status codes

### 3. Acceptance Tests (`CheckoutAcceptanceTest.java`)

-   End-to-end scenarios simulating real user workflows
-   Tests complete checkout processes

## Design Decisions

### 1. Stateful Session Management

-   Each checkout maintains its own session using UUID
-   Sessions stored in-memory using `ConcurrentHashMap` for thread safety
-   Sessions automatically cleaned up after checkout completion
-   Supports concurrent checkouts from multiple users

### 2. Service Layer Architecture

-   **Separation of Concerns**: CheckoutService handles session orchestration, PricingCalculationService handles pricing logic
-   **Single Responsibility Principle**: Each service has one clear purpose

### 3. Pricing Strategy Pattern

-   Multi-price discounts applied at item level
-   Bundle discounts calculated across cart
-   Discounts shown separately in receipt for transparency

### 5. Domain-Driven Design

-   Clear separation of concerns (models, services, controllers)
-   DTOs for API contracts

## Author

Piotr Śmiałek

piotrsmialek10@gmail.com

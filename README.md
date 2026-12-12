
# HomeAssist — Residential Maintenance Management System

## About the Project

HomeAssist is a full-stack web application developed to simplify residential maintenance management. It provides a common platform where residents can raise maintenance requests, technicians can manage assigned jobs, and administrators can oversee maintenance operations.

The idea behind HomeAssist is to replace manual maintenance coordination with a structured digital workflow, making it easier to manage service requests, technician availability, job assignments, and maintenance progress.

The application follows a microservices architecture, with independent backend services, separate databases, and a centralized API Gateway.

## Features

### Resident
- Register and securely log in to the application.
- Raise maintenance requests based on service category and priority.
- View and track the status of submitted requests.
- Access maintenance request details and history.

### Technician
- Manage personal profiles, technical skills, and availability.
- View assigned maintenance requests.
- Accept and complete assigned jobs.
- Track ongoing and completed maintenance work.

### Administrator
- Monitor residential maintenance operations.
- Manage and coordinate maintenance requests.
- Oversee technician assignments and service progress.

## Technology Stack

| Component | Technology |
|---|---|
| Frontend | React.js, Vite, Tailwind CSS |
| Backend | Java, Spring Boot |
| Database | MySQL |
| Authentication | Spring Security, JWT |
| Data Persistence | Spring Data JPA, Hibernate |
| Architecture | Microservices |
| API Communication | REST APIs |
| Build Tool | Maven |
| Testing | JUnit, Postman |
| Version Control | Git and GitHub |

## System Architecture

HomeAssist is divided into independent services, each responsible for a specific part of the application. The frontend communicates with the backend through an API Gateway, which routes incoming requests to the appropriate service.

```mermaid
flowchart TD
    A[React Frontend] --> B[API Gateway]
    B --> C[Authentication Service]
    B --> D[User Service]
    B --> E[Maintenance Service]
    B --> F[Technician Service]
    C --> G[(Auth Database)]
    D --> H[(User Database)]
    E --> I[(Maintenance Database)]
    F --> J[(Technician Database)]
    E -.-> D
    E -.-> F
    C -.-> D
    C -.-> F
```

## Microservices

| Service | Description |
|---|---|
| API Gateway | Acts as the central entry point for frontend requests and routes them to the appropriate backend service. |
| Authentication Service | Handles account authentication, password security, and JWT generation. |
| User Service | Manages resident information and user profiles. |
| Maintenance Service | Handles maintenance request creation, technician assignment, and request status updates. |
| Technician Service | Manages technician profiles, skills, availability, and assigned jobs. |

The database-per-service approach helps maintain separation of responsibilities and reduces dependencies between individual services.

## Maintenance Request Workflow

A maintenance request goes through the following stages:

```mermaid
flowchart LR
    A[Pending] --> B[Assigned]
    B --> C[Accepted]
    C --> D[Completed]
```

1. A resident submits a maintenance request by selecting a service category, describing the issue, and specifying its priority.
2. The request is assigned to a technician.
3. The technician accepts the assigned request.
4. Once the maintenance work is completed, the technician updates the request status.
5. The resident can track the progress through the application.

The supported maintenance categories include plumbing, electrical work, painting, carpentry, cleaning, appliance repair, and general maintenance.

## Project Structure

```text
HomeAssist/
├── api-gateway/
├── auth-service/
├── user-service/
├── maintenance-service/
├── technician-service/
├── frontend/
├── .gitignore
└── README.md
```

Each backend service contains its own controllers, service layer, repositories, entities, configuration, and relevant tests.

## Running the Project Locally

### Prerequisites

Ensure that the following tools are installed:

- Java 17
- Maven
- Node.js and npm
- MySQL
- Git

### Clone the Repository

```bash
git clone https://github.com/snehadebnath26/HomeAssist.git
cd HomeAssist
```

### Configure the Database

Create the required MySQL databases and configure the environment variables for each backend service.

Refer to the `.env.example` files for the required configuration, including database credentials, JWT keys, and internal service authentication settings.

### Start the Backend Services

Open separate terminals from the project root and start each service.

Authentication Service:

```bash
cd auth-service
mvn spring-boot:run
```

User Service:

```bash
cd user-service
mvn spring-boot:run
```

Technician Service:

```bash
cd technician-service
mvn spring-boot:run
```

Maintenance Service:

```bash
cd maintenance-service
mvn spring-boot:run
```

API Gateway:

```bash
cd api-gateway
mvn spring-boot:run
```

### Start the Frontend

```bash
cd frontend
npm install
npm run dev
```

Once the services are running, open the application at:

http://localhost:5173

## Security and Authentication

The application uses JWT-based authentication and role-based access control to restrict access according to user responsibilities.

Passwords are securely hashed, API endpoints are protected, and internal service communication incorporates authentication mechanisms. Sensitive configuration values are managed separately from the source code.

## Testing

Backend services include automated tests covering service logic, authentication, authorization, request handling, and maintenance workflows.

REST API endpoints were also tested using Postman to validate individual service functionality and inter-service communication.

## What I Learned

Developing HomeAssist helped me gain practical experience in designing and implementing a distributed application using microservices.

Through this project, I worked with independent service development, database management, REST API integration, JWT authentication, role-based authorization, and frontend-backend communication.

It also helped me understand the challenges of coordinating multiple services, maintaining consistent application state, handling service-level errors, and managing dependencies in a distributed system.

## Future Improvements

- Real-time maintenance status notifications.
- Automated technician recommendations based on skills and availability.
- Resident feedback and technician rating system.
- Maintenance analytics and reporting dashboard.
- Docker-based deployment and cloud hosting.

## Author

**Sneha Debnath**

Computer Science and Engineering  
Ramaiah Institute of Technology, Bengaluru

GitHub: [snehadebnath26](https://github.com/snehadebnath26)

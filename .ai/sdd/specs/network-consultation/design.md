# Technical Design: Network Line and Stop Consultation

**Feature Name:** Network Line and Stop Consultation  
**Directory:** `.ai/sdd/specs/network-consultation/design.md`  
**SDLC Phase:** PL6 — Part 3: Preliminary Design  
**Status:** Initial Design (Draft for Team Review)

---

## 1. Main Components & Responsibilities

The feature spans three physical layers aligned with [`.ai/steering/tech-stack.md`]:

```mermaid
flowchart TD
    subgraph CLIENT["Client Layer"]
        SPA["React 19 + TypeScript (Vite SPA)<br/>Network View & Line/Stop Display"]
    end

    subgraph INGRESS["Reverse Proxy / Gateway"]
        GW["API Gateway (Nginx)<br/>Routes /api/v1/lines/* and /api/v1/stops/*"]
    end

    subgraph CORE_SERVICE["Core Service — Java 21 (Spring Boot 3)"]
        CTRL["LineController, StopController<br/>GET /api/v1/lines, /api/v1/stops"]
        SVC["LineService, StopService<br/>Read-only business logic"]
        REPO["LineRepository, StopRepository<br/>Spring Data JPA"]
    end

    subgraph PERSISTENCE["Database Layer"]
        DB[("PostgreSQL 16 (core_db)<br/>lines, stops tables")]
    end

    SPA -->|HTTP GET| GW
    GW -->|Proxy Pass| CTRL
    CTRL --> SVC
    SVC --> REPO
    REPO --> DB
```

| Component | Responsibility | Tech Stack |
|---|---|---|
| **Web App (Frontend)** | Renders the network view, displays lines and stops, shows line details with ordered stops. | React 19, TypeScript, Tailwind CSS, shadcn/ui, TanStack Query |
| **API Gateway (Nginx)** | Acts as reverse proxy on port 80/443; routes `/api/v1/lines/*` and `/api/v1/stops/*` requests to the Core Service container, handles CORS headers, and terminates SSL. | Nginx 1.27 Alpine |
| **Core Service (Backend)** | Provides read-only endpoints for lines, stops, and schedules. Retrieves and returns network data without modifications. | Java 21, Spring Boot 3.3+, Spring Data JPA, Spring Web |
| **Database (`core_db`)** | Stores the `lines` and `stops` tables with proper relationships and ordered sequences. | PostgreSQL 16 |

---

## 2. Relevant Domain Entities & Data Structures

### 2.1 Database Schema (PostgreSQL `core_db`)
In accordance with [`.ai/steering/conventions.md`]:
- Plural snake_case table names: `lines`, `stops`
- Standard columns: `id` (UUID), `created_at`, `updated_at`
- Ordered stop sequence maintained via array or join table with sequence column

```sql
-- Flyway Migration: V2__create_lines_and_stops_tables.sql
CREATE TABLE lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE stops (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    location JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE line_stop_sequence (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    line_id UUID NOT NULL REFERENCES lines(id) ON DELETE CASCADE,
    stop_id UUID NOT NULL REFERENCES stops(id) ON DELETE CASCADE,
    sequence_order INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(line_id, stop_id),
    UNIQUE(line_id, sequence_order)
);

CREATE INDEX idx_line_stop_line_id ON line_stop_sequence(line_id);
CREATE INDEX idx_line_stop_sequence_order ON line_stop_sequence(line_id, sequence_order);
```

### 2.2 Backend Domain Entity (Java / JPA)
```java
package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "lines")
public class Line {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(length = 1024)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "line", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequenceOrder ASC")
    private List<LineStopSequence> stopSequence = new ArrayList<>();

    // Constructors, Getters, Setters
}

@Entity
@Table(name = "stops")
public class Stop {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "jsonb")
    private String location; // {"latitude": number, "longitude": number}

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Constructors, Getters, Setters
}

@Entity
@Table(name = "line_stop_sequence")
public class LineStopSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "line_id", nullable = false)
    private Line line;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stop_id", nullable = false)
    private Stop stop;

    @Column(name = "sequence_order", nullable = false)
    private int sequenceOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Constructors, Getters, Setters
}
```

### 2.3 Data Transfer Objects (DTOs)
```java
// LineDto.java
package com.metroisjustabus.core.dto;

import java.util.List;
import java.util.UUID;

public record LineDto(
    UUID id,
    String name,
    String description,
    List<UUID> stopIds
) {}

// LineDetailDto.java
public record LineDetailDto(
    UUID id,
    String name,
    String description,
    List<StopSummaryDto> stops
) {}

// StopSummaryDto.java
public record StopSummaryDto(
    UUID id,
    String name,
    Integer sequenceOrder
) {}

// StopDto.java
public record StopDto(
    UUID id,
    String name,
    String location,
    List<UUID> lineIds
) {}

// StopDetailDto.java
public record StopDetailDto(
    UUID id,
    String name,
    String location,
    List<LineSummaryDto> lines
) {}

// LineSummaryDto.java
public record LineSummaryDto(
    UUID id,
    String name
) {}
```

---

## 3. Interfaces & Component Interactions

### Route: `GET /api/v1/lines`

- **Request Headers:** None required (public endpoint)
- **Request Payload:** None
- **Success Response (`200 OK`):**
  ```json
  [
    {
      "id": "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
      "name": "Blue Line",
      "description": "Main line connecting city center to university",
      "stopIds": ["550e8400-e29b-41d4-a716-446655440000", "550e8400-e29b-41d4-a716-446655440001"]
    },
    {
      "id": "b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12",
      "name": "Red Line",
      "description": "North-South line",
      "stopIds": ["550e8400-e29b-41d4-a716-446655440002", "550e8400-e29b-41d4-a716-446655440003"]
    }
  ]
  ```

### Route: `GET /api/v1/lines/{lineId}`

- **Request Headers:** None required
- **Request Payload:** None
- **Success Response (`200 OK`):**
  ```json
  {
    "id": "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
    "name": "Blue Line",
    "description": "Main line connecting city center to university",
    "stops": [
      {
        "id": "550e8400-e29b-41d4-a716-446655440000",
        "name": "City Center Station",
        "sequenceOrder": 1
      },
      {
        "id": "550e8400-e29b-41d4-a716-446655440001",
        "name": "University Campus",
        "sequenceOrder": 2
      }
    ]
  }
  ```

### Route: `GET /api/v1/stops`

- **Request Headers:** None required
- **Request Payload:** None
- **Success Response (`200 OK`):**
  ```json
  [
    {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "name": "City Center Station",
      "location": "{\"latitude\": 40.2115, \"longitude\": -8.4291}",
      "lineIds": ["a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11", "c0eebc99-9c0b-4ef8-bb6d-6bb9bd380a13"]
    },
    {
      "id": "550e8400-e29b-41d4-a716-446655440001",
      "name": "University Campus",
      "location": "{\"latitude\": 40.2145, \"longitude\": -8.4321}",
      "lineIds": ["a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11"]
    }
  ]
  ```

### Route: `GET /api/v1/stops/{stopId}`

- **Request Headers:** None required
- **Request Payload:** None
- **Success Response (`200 OK`):**
  ```json
  {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "name": "City Center Station",
    "location": "{\"latitude\": 40.2115, \"longitude\": -8.4291}",
    "lines": [
      {
        "id": "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
        "name": "Blue Line"
      },
      {
        "id": "c0eebc99-9c0b-4ef8-bb6d-6bb9bd380a13",
        "name": "Green Line"
      }
    ]
  }
  ```

- **Not Found Response (`404 Not Found`):**
  ```json
  {
    "error": {
      "code": "LINE_NOT_FOUND",
      "message": "The requested line does not exist."
    }
  }
  ```

---

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Passenger as Unauthenticated Passenger
    participant WebApp as React Frontend
    participant Gateway as Nginx (API Gateway)
    participant Core as Core Service (Spring Boot)
    participant DB as PostgreSQL (core_db)

    Passenger->>WebApp: Navigates to Network View
    WebApp->>Gateway: GET /api/v1/lines
    Gateway->>Core: Proxies to http://core-service:8080/api/v1/lines
    Core->>DB: SELECT * FROM lines ORDER BY name
    DB-->>Core: Returns line records
    Core->>DB: For each line, SELECT stop_id, sequence_order FROM line_stop_sequence WHERE line_id = ? ORDER BY sequence_order
    DB-->>Core: Returns ordered stop sequences
    Core-->>Gateway: 200 OK with LineDto array
    Gateway-->>WebApp: 200 OK with LineDto array
    WebApp-->>Passenger: Displays list of lines

    Passenger->>WebApp: Clicks on "Blue Line"
    WebApp->>Gateway: GET /api/v1/lines/a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11
    Gateway->>Core: Proxies to core-service
    Core->>DB: SELECT * FROM lines WHERE id = ?
    DB-->>Core: Returns line record
    Core->>DB: SELECT s.id, s.name, ls.sequence_order FROM line_stop_sequence ls JOIN stops s ON ls.stop_id = s.id WHERE ls.line_id = ? ORDER BY ls.sequence_order
    DB-->>Core: Returns ordered stops
    Core-->>Gateway: 200 OK with LineDetailDto
    Gateway-->>WebApp: 200 OK with LineDetailDto
    WebApp-->>Passenger: Displays line with ordered stops
```

---

## 5. Important Design Decisions, Alternatives & Assumptions

| Decision / Alternative | Selected Option | Justification |
|---|---|---|
| **Stop-Line Relationship** | Join table with sequence column (`line_stop_sequence`) | Maintains explicit ordering of stops in a line. Alternative array column in PostgreSQL was rejected due to lack of referential integrity and harder querying. |
| **Location Storage** | JSONB column for latitude/longitude | Provides flexibility for future geographic queries while keeping schema simple. Avoids separate table for coordinates. |
| **Read-Only Endpoints** | No authentication required for GET endpoints | Per AS-19, public network information is accessible without authentication. Aligns with open data principles for transit systems. |
| **DTO Granularity** | Separate summary and detail DTOs | Allows optimized responses: list views use lightweight DTOs, detail views include full information. Prevents over-fetching. |
| **Order Preservation** | Database-level sequence column with ORDER BY | Ensures stop order is always maintained as defined by staff, regardless of application logic changes. |
| **No Caching Layer** | Direct database queries | Pilot scale (~20 lines, ~300 stops) doesn't require caching. Can be added later if performance issues arise. |
| **Unresolved / Deferred Decisions** | Pagination | Deferred to post-MVP if pilot scale proves insufficient (see Open Questions in requirements.md). |

---

## 6. Failure Handling, Security & Consistency Considerations

1. **Security & Privacy (RNF-009):**
   - **No Authentication Required:** All network consultation endpoints are publicly accessible, consistent with AS-19.
   - **No PII Exposure:** Endpoints return only network structure data (line names, stop names, locations); no passenger data is exposed.
   - **Input Validation:** UUID parameters are validated for format before database queries to prevent injection.
   - **Rate Limiting:** Public endpoints implement rate limiting (e.g., 100 requests/minute per IP) at the API Gateway level to prevent abuse and protect backend resources. This is particularly important as these are unauthenticated, public endpoints that could be targeted for scraping or DoS attacks.

2. **Fault Tolerance (RNF-003, RNF-004):**
   - If PostgreSQL is temporarily unreachable, Spring Boot's global exception handler returns HTTP `503 Service Unavailable`.
   - Failures in network consultation do not affect other Core Service operations (ticketing, auth, disruptions).
   - API Gateway (Nginx) provides an additional layer of resilience with connection pooling and retry mechanisms.

3. **Data Integrity:**
   - Foreign key constraints ensure referential integrity between lines, stops, and the sequence table.
   - Unique constraints prevent duplicate line-stop entries and duplicate sequence orders within a line.
   - All read operations are isolated and do not lock tables for writes.

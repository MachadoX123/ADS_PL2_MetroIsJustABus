# Technical Design: User Account Creation

**Feature Name:** User Account Creation  
**Directory:** `.ai/sdd/specs/account-creation/design.md`  
**SDLC Phase:** PL6 — Part 3: Preliminary Design  
**Status:** Initial Design (Draft for Team Review)  

---

## 1. Main Components & Responsibilities

The feature spans three physical layers aligned with [`.ai/steering/tech-stack.md`](file:///c:/Users/ricar/Desktop/ADS_PL2_MetroIsJustABus/.ai/steering/tech-stack.md):

```drawio
<mxfile>
  <diagram id="ixzZNwPDWZmSoSZ_Qt7o" name="Page-1">
    <mxGraphModel dx="2" dy="1" grid="0" gridSize="10" guides="1" tooltips="0" connect="0" arrows="0" fold="0" page="0" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="ruI0dT-arVbkQ411Y_jY-0" />
        <mxCell id="ruI0dT-arVbkQ411Y_jY-1" parent="ruI0dT-arVbkQ411Y_jY-0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;flowchart TD\n    subgraph CLIENT[\&quot;Client Layer\&quot;]\n        SPA[\&quot;React 19 + TypeScript (Vite SPA)&lt;br/&gt;Registration Form &amp; Client Validation\&quot;]\n    end\n\n    subgraph INGRESS[\&quot;Reverse Proxy / Gateway\&quot;]\n        GW[\&quot;API Gateway (Nginx)&lt;br/&gt;Routes /api/v1/auth/*\&quot;]\n    end\n\n    subgraph CORE_SERVICE[\&quot;Core Service — Java 21 (Spring Boot 3)\&quot;]\n        CTRL[\&quot;AuthController&lt;br/&gt;POST /api/v1/auth/register\&quot;]\n        SVC[\&quot;AuthService&lt;br/&gt;Normalization, Hashing &amp; Token Generation\&quot;]\n        SEC[\&quot;Security &amp; JwtTokenProvider&lt;br/&gt;BCrypt (cost 12) &amp; JWT Signing\&quot;]\n        REPO[\&quot;UserRepository&lt;br/&gt;Spring Data JPA\&quot;]\n    end\n\n    subgraph PERSISTENCE[\&quot;Database Layer\&quot;]\n        DB[(\&quot;PostgreSQL 16 (core_db)&lt;br/&gt;users table\&quot;)]\n    end\n\n    SPA --&gt;|HTTP POST| GW\n    GW --&gt;|Proxy Pass| CTRL\n    CTRL --&gt; SVC\n    SVC --&gt; SEC\n    SVC --&gt; REPO\n    REPO --&gt; DB&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="BKrPeYtu0B9tgpL-afY3-0">
          <mxCell connectable="0" parent="ruI0dT-arVbkQ411Y_jY-1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Client Layer" mermaidId="n:CLIENT" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Client Layer" id="ruI0dT-arVbkQ411Y_jY-2">
          <mxCell parent="BKrPeYtu0B9tgpL-afY3-0" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="143" width="397" x="79" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="React 19 + TypeScript (Vite SPA)&#xa;Registration Form &amp; Client Validation" mermaidId="n:SPA" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="React 19 + TypeScript (Vite SPA)&#xa;Registration Form &amp; Client Validation" id="ruI0dT-arVbkQ411Y_jY-3">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="73" width="327" x="35" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Reverse Proxy / Gateway" mermaidId="n:INGRESS" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Reverse Proxy / Gateway" id="ruI0dT-arVbkQ411Y_jY-4">
          <mxCell parent="BKrPeYtu0B9tgpL-afY3-0" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="143" width="292" x="132" y="202" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="API Gateway (Nginx)&#xa;Routes /api/v1/auth/*" mermaidId="n:GW" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="API Gateway (Nginx)&#xa;Routes /api/v1/auth/*" id="ruI0dT-arVbkQ411Y_jY-5">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-4" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="73" width="222" x="35" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Core Service — Java 21 (Spring Boot 3)" mermaidId="n:CORE_SERVICE" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Core Service — Java 21 (Spring Boot 3)" id="ruI0dT-arVbkQ411Y_jY-6">
          <mxCell parent="BKrPeYtu0B9tgpL-afY3-0" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="389" width="573" x="19" y="394" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="AuthController&#xa;POST /api/v1/auth/register" mermaidId="n:CTRL" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="AuthController&#xa;POST /api/v1/auth/register" id="ruI0dT-arVbkQ411Y_jY-7">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="73" width="260" x="129" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="AuthService&#xa;Normalization, Hashing &amp; Token Generation" mermaidId="n:SVC" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="AuthService&#xa;Normalization, Hashing &amp; Token Generation" id="ruI0dT-arVbkQ411Y_jY-8">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="73" width="373" x="72" y="168" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Security &amp; JwtTokenProvider&#xa;BCrypt (cost 12) &amp; JWT Signing" mermaidId="n:SEC" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Security &amp; JwtTokenProvider&#xa;BCrypt (cost 12) &amp; JWT Signing" id="ruI0dT-arVbkQ411Y_jY-9">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="73" width="282" x="256" y="291" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="UserRepository&#xa;Spring Data JPA" mermaidId="n:REPO" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="UserRepository&#xa;Spring Data JPA" id="ruI0dT-arVbkQ411Y_jY-10">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="73" width="171" x="35" y="291" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:CTRL-&gt;SVC#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="ruI0dT-arVbkQ411Y_jY-16">
          <mxCell edge="1" parent="ruI0dT-arVbkQ411Y_jY-6" source="ruI0dT-arVbkQ411Y_jY-7" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="ruI0dT-arVbkQ411Y_jY-8">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:SVC-&gt;SEC#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.72;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="ruI0dT-arVbkQ411Y_jY-17">
          <mxCell edge="1" parent="ruI0dT-arVbkQ411Y_jY-6" source="ruI0dT-arVbkQ411Y_jY-8" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.72;exitY=1;entryX=0.5;entryY=0;" target="ruI0dT-arVbkQ411Y_jY-9">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="397" y="266" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:SVC-&gt;REPO#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.28;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="ruI0dT-arVbkQ411Y_jY-18">
          <mxCell edge="1" parent="ruI0dT-arVbkQ411Y_jY-6" source="ruI0dT-arVbkQ411Y_jY-8" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.28;exitY=1;entryX=0.5;entryY=0;" target="ruI0dT-arVbkQ411Y_jY-10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="120" y="266" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Database Layer" mermaidId="n:PERSISTENCE" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Database Layer" id="ruI0dT-arVbkQ411Y_jY-11">
          <mxCell parent="BKrPeYtu0B9tgpL-afY3-0" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="151" width="259" x="10" y="813" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="PostgreSQL 16 (core_db)&#xa;users table" mermaidId="n:DB" mermaidBaseStyle="html=1;shape=cylinder3;boundedLbl=1;backgroundOutline=1;size=10;strokeWidth=1;whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="PostgreSQL 16 (core_db)&#xa;users table" id="ruI0dT-arVbkQ411Y_jY-12">
          <mxCell parent="ruI0dT-arVbkQ411Y_jY-11" style="html=1;shape=cylinder3;boundedLbl=1;backgroundOutline=1;size=10;strokeWidth=1;whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="81" width="189" x="35" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="HTTP POST" mermaidId="e:SPA-&gt;GW#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="HTTP POST" id="ruI0dT-arVbkQ411Y_jY-13">
          <mxCell edge="1" parent="BKrPeYtu0B9tgpL-afY3-0" source="ruI0dT-arVbkQ411Y_jY-3" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="ruI0dT-arVbkQ411Y_jY-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Proxy Pass" mermaidId="e:GW-&gt;CTRL#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="Proxy Pass" id="ruI0dT-arVbkQ411Y_jY-14">
          <mxCell edge="1" parent="BKrPeYtu0B9tgpL-afY3-0" source="ruI0dT-arVbkQ411Y_jY-5" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="ruI0dT-arVbkQ411Y_jY-7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:REPO-&gt;DB#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="ruI0dT-arVbkQ411Y_jY-15">
          <mxCell edge="1" parent="BKrPeYtu0B9tgpL-afY3-0" source="ruI0dT-arVbkQ411Y_jY-10" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="ruI0dT-arVbkQ411Y_jY-12">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

| Component | Responsibility | Tech Stack |
|---|---|---|
| **Web App (Frontend)** | Renders the `/register` view, executes client-side form validation, sends the registration payload, and stores the received JWT in client state (`useAuthStore`). | React 19, TypeScript, Tailwind CSS, shadcn/ui, Zustand |
| **API Gateway (Nginx)** | Acts as reverse proxy on port 80/443; routes `/api/v1/auth/*` requests to the Core Service container, handles CORS headers, and terminates SSL. | Nginx 1.27 Alpine |
| **Core Service (Backend)** | Validates input DTOs, enforces email normalization (trim/lowercase), executes password hashing, persists the new user, and signs the JWT session token. | Java 21, Spring Boot 3.3+, Spring Security, Spring Data JPA |
| **Database (`core_db`)** | Stores the `users` table with database-level uniqueness constraints and timestamps. | PostgreSQL 16 |

---

## 2. Relevant Domain Entities & Data Structures

### 2.1 Database Schema (PostgreSQL `core_db`)
In accordance with [`.ai/steering/conventions.md`](file:///c:/Users/ricar/Desktop/ADS_PL2_MetroIsJustABus/.ai/steering/conventions.md):
- Plural snake_case table name: `users`
- Standard columns: `id` (cuid string), `created_at`, `updated_at`
- Unique case-insensitive index on `email`.

```sql
-- Flyway Migration: V1__create_users_table.sql
CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(100),
    role VARCHAR(30) NOT NULL DEFAULT 'passenger',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_users_email_unique ON users(LOWER(email));
```

### 2.2 Backend Domain Entity (Java / JPA)
```java
package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @Column(length = 36)
    private String id; // cuid

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(length = 100)
    private String name;

    @Column(nullable = false, length = 30)
    private String role; // "passenger" | "staff"

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Constructors, Getters, Setters
}
```

### 2.3 Data Transfer Objects (DTOs)
```java
// RegisterRequestDto.java
public record RegisterRequestDto(
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email address format")
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters long")
    String password,

    @Size(max = 100, message = "Name must not exceed 100 characters")
    String name
) {}

// RegisterResponseDto.java
public record RegisterResponseDto(
    UserSummaryDto user,
    String token
) {}

// UserSummaryDto.java (Excludes password_hash)
public record UserSummaryDto(
    String id,
    String email,
    String name,
    String role,
    Instant createdAt
) {}
```

---

## 3. Interfaces & Component Interactions

### Route: `POST /api/v1/auth/register`

- **Request Headers:** `Content-Type: application/json`
- **Request Payload:**
  ```json
  {
    "email": "carlos.mendes@example.com",
    "password": "Password123",
    "name": "Carlos Mendes"
  }
  ```

- **Success Response (`201 Created`):**
  ```json
  {
    "user": {
      "id": "ckw9xyz12000001l8abc12345",
      "email": "carlos.mendes@example.com",
      "name": "Carlos Mendes",
      "role": "passenger",
      "createdAt": "2026-10-27T16:20:00Z"
    },
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
  }
  ```

- **Duplicate Email Conflict (`409 Conflict`):**
  ```json
  {
    "error": {
      "code": "EMAIL_ALREADY_EXISTS",
      "message": "An account with this email address already exists."
    }
  }
  ```

- **Validation Failure (`400 Bad Request`):**
  ```json
  {
    "error": {
      "code": "VALIDATION_ERROR",
      "message": "Password must be at least 8 characters long."
    }
  }
  ```

---

## 4. Sequence Diagram

```drawio
<mxfile>
  <diagram id="BFfDDf3osjRSvJ0--D3p" name="Page-1">
    <mxGraphModel dx="2" dy="1" grid="0" gridSize="10" guides="1" tooltips="0" connect="0" arrows="0" fold="0" page="0" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-0" />
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-1" parent="6bElBCoA6Ie8R9PsLFSR-0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;sequenceDiagram\n    autonumber\n    actor Passenger as Unauthenticated Passenger\n    participant WebApp as React Frontend\n    participant Gateway as Nginx (API Gateway)\n    participant Core as Core Service (Spring Boot)\n    participant DB as PostgreSQL (core_db)\n\n    Passenger-&gt;&gt;WebApp: Inputs email, password, and name\n    WebApp-&gt;&gt;WebApp: Client-side validation (email format, password &gt;= 8 chars)\n    WebApp-&gt;&gt;Gateway: POST /api/v1/auth/register\n    Gateway-&gt;&gt;Core: Proxies to http://core-service:8080/api/v1/auth/register\n    Core-&gt;&gt;Core: Validate Jakarta annotations (@Valid DTO)\n\n    alt Validation Fails (e.g., password &lt; 8 chars)\n        Core--&gt;&gt;Gateway: 400 Bad Request { error: { code: \&quot;VALIDATION_ERROR\&quot;, ... } }\n        Gateway--&gt;&gt;WebApp: 400 Bad Request\n        WebApp--&gt;&gt;Passenger: Highlights input errors inline\n    else Validation Passes\n        Core-&gt;&gt;Core: Normalize email: trim() + toLowerCase()\n        Core-&gt;&gt;DB: SELECT id FROM users WHERE LOWER(email) = LOWER(:email)\n        alt Email Already Registered\n            DB--&gt;&gt;Core: Record found\n            Core--&gt;&gt;Gateway: 409 Conflict { error: { code: \&quot;EMAIL_ALREADY_EXISTS\&quot;, ... } }\n            Gateway--&gt;&gt;WebApp: 409 Conflict\n            WebApp--&gt;&gt;Passenger: Displays \&quot;An account with this email address already exists.\&quot;\n        else Email is Available\n            Core-&gt;&gt;Core: Hash password with BCrypt (cost factor 12)\n            Core-&gt;&gt;Core: Generate cuid string for user id\n            Core-&gt;&gt;DB: INSERT INTO users (id, email, password_hash, name, role, ...)\n            DB--&gt;&gt;Core: Commit successful\n            Core-&gt;&gt;Core: Generate signed JWT (sub: id, role: \&quot;passenger\&quot;, exp: 24h)\n            Core--&gt;&gt;Gateway: 201 Created { user, token }\n            Gateway--&gt;&gt;WebApp: 201 Created { user, token }\n            WebApp-&gt;&gt;WebApp: Store JWT in Zustand store &amp; set auth state\n            WebApp--&gt;&gt;Passenger: Redirects to dashboard / ticket catalog\n        end\n    end&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="c8QhS_rYeERu61ENH2r2-0">
          <mxCell connectable="0" parent="6bElBCoA6Ie8R9PsLFSR-1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Unauthenticated Passenger" mermaidId="n:Passenger" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Unauthenticated Passenger" id="6bElBCoA6Ie8R9PsLFSR-2">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="2124" width="150" x="35" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="React Frontend" mermaidId="n:WebApp" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="React Frontend" id="6bElBCoA6Ie8R9PsLFSR-3">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="2099" width="150" x="517" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Nginx (API Gateway)" mermaidId="n:Gateway" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Nginx (API Gateway)" id="6bElBCoA6Ie8R9PsLFSR-4">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="2099" width="150" x="767" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Core Service (Spring Boot)" mermaidId="n:Core" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Core Service (Spring Boot)" id="6bElBCoA6Ie8R9PsLFSR-5">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="2099" width="150" x="1250" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="PostgreSQL (core_db)" mermaidId="n:DB" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="PostgreSQL (core_db)" id="6bElBCoA6Ie8R9PsLFSR-6">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;elbowEdgeStyle&quot;,&quot;elbow&quot;:&quot;vertical&quot;,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="2099" width="150" x="1744" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="alt" mermaidId="n:f0" mermaidBaseStyle="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" mermaidBaseValue="alt" id="6bElBCoA6Ie8R9PsLFSR-7">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" vertex="1">
            <mxGeometry height="1538" width="1909" x="10" y="476" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-8" parent="6bElBCoA6Ie8R9PsLFSR-7" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Validation Fails (e.g., password &lt; 8 chars)]" vertex="1">
          <mxGeometry height="16" width="1855" x="54" y="2" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-9" parent="6bElBCoA6Ie8R9PsLFSR-7" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="1909" y="276" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-10" parent="6bElBCoA6Ie8R9PsLFSR-7" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Validation Passes]" vertex="1">
          <mxGeometry height="16" width="1909" y="278" as="geometry" />
        </mxCell>
        <UserObject label="alt" mermaidId="n:f1" mermaidBaseStyle="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" mermaidBaseValue="alt" id="6bElBCoA6Ie8R9PsLFSR-11">
          <mxCell parent="c8QhS_rYeERu61ENH2r2-0" style="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" vertex="1">
            <mxGeometry height="1094" width="1889" x="20" y="900" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-12" parent="6bElBCoA6Ie8R9PsLFSR-11" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Email Already Registered]" vertex="1">
          <mxGeometry height="16" width="1835" x="54" y="2" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-13" parent="6bElBCoA6Ie8R9PsLFSR-11" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="1889" y="330" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-14" parent="6bElBCoA6Ie8R9PsLFSR-11" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Email is Available]" vertex="1">
          <mxGeometry height="16" width="1889" y="332" as="geometry" />
        </mxCell>
        <UserObject label="Inputs email, password, and name" mermaidId="e:Passenger-&gt;WebApp#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Inputs email, password, and name" id="6bElBCoA6Ie8R9PsLFSR-15">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-2" style="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="351" y="119" />
              </Array>
              <mxPoint x="110" y="119" as="sourcePoint" />
              <mxPoint x="592" y="119" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-16" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="1" vertex="1">
          <mxGeometry height="20" width="20" x="100" y="109" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:WebApp-&gt;WebApp#0" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-17">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-3" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="627" y="227" />
                <mxPoint x="631" y="239" />
                <mxPoint x="627" y="251" />
              </Array>
              <mxPoint x="592" y="227" as="sourcePoint" />
              <mxPoint x="592" y="251" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-18" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Client-side validation (email format, password &gt;= 8 chars)" vertex="1">
          <mxGeometry height="18" width="200" x="492" y="203" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-19" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="2" vertex="1">
          <mxGeometry height="20" width="20" x="582" y="217" as="geometry" />
        </mxCell>
        <UserObject label="POST /api/v1/auth/register" mermaidId="e:WebApp-&gt;Gateway#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="POST /api/v1/auth/register" id="6bElBCoA6Ie8R9PsLFSR-20">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-3" style="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="717" y="301" />
              </Array>
              <mxPoint x="592" y="301" as="sourcePoint" />
              <mxPoint x="842" y="301" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-21" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="3" vertex="1">
          <mxGeometry height="20" width="20" x="582" y="291" as="geometry" />
        </mxCell>
        <UserObject label="Proxies to http://core-service:8080/api/v1/auth/register" mermaidId="e:Gateway-&gt;Core#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Proxies to http://core-service:8080/api/v1/auth/register" id="6bElBCoA6Ie8R9PsLFSR-22">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-4" style="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1084" y="345" />
              </Array>
              <mxPoint x="842" y="345" as="sourcePoint" />
              <mxPoint x="1325" y="345" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-23" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="4" vertex="1">
          <mxGeometry height="20" width="20" x="832" y="335" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:Core-&gt;Core#0" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-24">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1360" y="436" />
                <mxPoint x="1364" y="448" />
                <mxPoint x="1360" y="460" />
              </Array>
              <mxPoint x="1325" y="436" as="sourcePoint" />
              <mxPoint x="1325" y="460" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-25" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Validate Jakarta annotations (@Valid DTO)" vertex="1">
          <mxGeometry height="18" width="200" x="1225" y="412" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-26" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="5" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="426" as="geometry" />
        </mxCell>
        <UserObject label="400 Bad Request { error: { code: &quot;VALIDATION_ERROR&quot;, ... } }" mermaidId="e:Core-&gt;Gateway#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="400 Bad Request { error: { code: &quot;VALIDATION_ERROR&quot;, ... } }" id="6bElBCoA6Ie8R9PsLFSR-27">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1084" y="551" />
              </Array>
              <mxPoint x="1325" y="551" as="sourcePoint" />
              <mxPoint x="842" y="551" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-28" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="6" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="541" as="geometry" />
        </mxCell>
        <UserObject label="400 Bad Request" mermaidId="e:Gateway-&gt;WebApp#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="400 Bad Request" id="6bElBCoA6Ie8R9PsLFSR-29">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="717" y="605" />
              </Array>
              <mxPoint x="842" y="605" as="sourcePoint" />
              <mxPoint x="592" y="605" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-30" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="7" vertex="1">
          <mxGeometry height="20" width="20" x="832" y="595" as="geometry" />
        </mxCell>
        <UserObject label="Highlights input errors inline" mermaidId="e:WebApp-&gt;Passenger#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Highlights input errors inline" id="6bElBCoA6Ie8R9PsLFSR-31">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="351" y="659" />
              </Array>
              <mxPoint x="592" y="659" as="sourcePoint" />
              <mxPoint x="110" y="659" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-32" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="8" vertex="1">
          <mxGeometry height="20" width="20" x="582" y="649" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:Core-&gt;Core#1" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-33">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1360" y="796" />
                <mxPoint x="1364" y="808" />
                <mxPoint x="1360" y="820" />
              </Array>
              <mxPoint x="1325" y="796" as="sourcePoint" />
              <mxPoint x="1325" y="820" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-34" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Normalize email: trim() + toLowerCase()" vertex="1">
          <mxGeometry height="18" width="200" x="1225" y="772" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-35" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="9" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="786" as="geometry" />
        </mxCell>
        <UserObject label="SELECT id FROM users WHERE LOWER(email) = LOWER(:email)" mermaidId="e:Core-&gt;DB#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="SELECT id FROM users WHERE LOWER(email) = LOWER(:email)" id="6bElBCoA6Ie8R9PsLFSR-36">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1572" y="880" />
              </Array>
              <mxPoint x="1325" y="880" as="sourcePoint" />
              <mxPoint x="1819" y="880" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-37" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="10" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="870" as="geometry" />
        </mxCell>
        <UserObject label="Record found" mermaidId="e:DB-&gt;Core#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Record found" id="6bElBCoA6Ie8R9PsLFSR-38">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-6" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1572" y="975" />
              </Array>
              <mxPoint x="1819" y="975" as="sourcePoint" />
              <mxPoint x="1325" y="975" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-39" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="11" vertex="1">
          <mxGeometry height="20" width="20" x="1809" y="965" as="geometry" />
        </mxCell>
        <UserObject label="409 Conflict { error: { code: &quot;EMAIL_ALREADY_EXISTS&quot;, ... } }" mermaidId="e:Core-&gt;Gateway#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="409 Conflict { error: { code: &quot;EMAIL_ALREADY_EXISTS&quot;, ... } }" id="6bElBCoA6Ie8R9PsLFSR-40">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1084" y="1029" />
              </Array>
              <mxPoint x="1325" y="1029" as="sourcePoint" />
              <mxPoint x="842" y="1029" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-41" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="12" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="1019" as="geometry" />
        </mxCell>
        <UserObject label="409 Conflict" mermaidId="e:Gateway-&gt;WebApp#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="409 Conflict" id="6bElBCoA6Ie8R9PsLFSR-42">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="717" y="1083" />
              </Array>
              <mxPoint x="842" y="1083" as="sourcePoint" />
              <mxPoint x="592" y="1083" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-43" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="13" vertex="1">
          <mxGeometry height="20" width="20" x="832" y="1073" as="geometry" />
        </mxCell>
        <UserObject label="Displays &quot;An account with this email address already exists.&quot;" mermaidId="e:WebApp-&gt;Passenger#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Displays &quot;An account with this email address already exists.&quot;" id="6bElBCoA6Ie8R9PsLFSR-44">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="351" y="1137" />
              </Array>
              <mxPoint x="592" y="1137" as="sourcePoint" />
              <mxPoint x="110" y="1137" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-45" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="14" vertex="1">
          <mxGeometry height="20" width="20" x="582" y="1127" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:Core-&gt;Core#2" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-46">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1360" y="1274" />
                <mxPoint x="1364" y="1286" />
                <mxPoint x="1360" y="1298" />
              </Array>
              <mxPoint x="1325" y="1274" as="sourcePoint" />
              <mxPoint x="1325" y="1298" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-47" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Hash password with BCrypt (cost factor 12)" vertex="1">
          <mxGeometry height="18" width="200" x="1225" y="1250" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-48" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="15" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="1264" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:Core-&gt;Core#3" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-49">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1360" y="1405" />
                <mxPoint x="1364" y="1417" />
                <mxPoint x="1360" y="1429" />
              </Array>
              <mxPoint x="1325" y="1405" as="sourcePoint" />
              <mxPoint x="1325" y="1429" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-50" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Generate cuid string for user id" vertex="1">
          <mxGeometry height="18" width="200" x="1225" y="1381" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-51" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="16" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="1395" as="geometry" />
        </mxCell>
        <UserObject label="INSERT INTO users (id, email, password_hash, name, role, ...)" mermaidId="e:Core-&gt;DB#1" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="INSERT INTO users (id, email, password_hash, name, role, ...)" id="6bElBCoA6Ie8R9PsLFSR-52">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1572" y="1489" />
              </Array>
              <mxPoint x="1325" y="1489" as="sourcePoint" />
              <mxPoint x="1819" y="1489" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-53" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="17" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="1479" as="geometry" />
        </mxCell>
        <UserObject label="Commit successful" mermaidId="e:DB-&gt;Core#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Commit successful" id="6bElBCoA6Ie8R9PsLFSR-54">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-6" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1572" y="1543" />
              </Array>
              <mxPoint x="1819" y="1543" as="sourcePoint" />
              <mxPoint x="1325" y="1543" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-55" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="18" vertex="1">
          <mxGeometry height="20" width="20" x="1809" y="1533" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:Core-&gt;Core#4" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-56">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1360" y="1661" />
                <mxPoint x="1364" y="1673" />
                <mxPoint x="1360" y="1685" />
              </Array>
              <mxPoint x="1325" y="1661" as="sourcePoint" />
              <mxPoint x="1325" y="1685" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-57" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Generate signed JWT (sub: id, role: &quot;passenger&quot;, exp: 24h)" vertex="1">
          <mxGeometry height="18" width="200" x="1225" y="1637" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-58" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="19" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="1651" as="geometry" />
        </mxCell>
        <UserObject label="201 Created { user, token }" mermaidId="e:Core-&gt;Gateway#2" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="201 Created { user, token }" id="6bElBCoA6Ie8R9PsLFSR-59">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-5" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1084" y="1745" />
              </Array>
              <mxPoint x="1325" y="1745" as="sourcePoint" />
              <mxPoint x="842" y="1745" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-60" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="20" vertex="1">
          <mxGeometry height="20" width="20" x="1315" y="1735" as="geometry" />
        </mxCell>
        <UserObject label="201 Created { user, token }" mermaidId="e:Gateway-&gt;WebApp#2" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="201 Created { user, token }" id="6bElBCoA6Ie8R9PsLFSR-61">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="717" y="1799" />
              </Array>
              <mxPoint x="842" y="1799" as="sourcePoint" />
              <mxPoint x="592" y="1799" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-62" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="21" vertex="1">
          <mxGeometry height="20" width="20" x="832" y="1789" as="geometry" />
        </mxCell>
        <UserObject label="" mermaidId="e:WebApp-&gt;WebApp#1" mermaidBaseStyle="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="" id="6bElBCoA6Ie8R9PsLFSR-63">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-3" style="edgeStyle=none;curved=1;endArrow=block;endSize=9;verticalAlign=bottom;align=center;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="627" y="1900" />
                <mxPoint x="631" y="1912" />
                <mxPoint x="627" y="1924" />
              </Array>
              <mxPoint x="592" y="1900" as="sourcePoint" />
              <mxPoint x="592" y="1924" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-64" parent="c8QhS_rYeERu61ENH2r2-0" style="text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;fontColor=light-dark(#333333,#cccccc);" value="Store JWT in Zustand store &amp; set auth state" vertex="1">
          <mxGeometry height="18" width="200" x="492" y="1876" as="geometry" />
        </mxCell>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-65" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="22" vertex="1">
          <mxGeometry height="20" width="20" x="582" y="1890" as="geometry" />
        </mxCell>
        <UserObject label="Redirects to dashboard / ticket catalog" mermaidId="e:WebApp-&gt;Passenger#2" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Redirects to dashboard / ticket catalog" id="6bElBCoA6Ie8R9PsLFSR-66">
          <mxCell edge="1" parent="c8QhS_rYeERu61ENH2r2-0" source="6bElBCoA6Ie8R9PsLFSR-3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;edgeStyle=elbowEdgeStyle;elbow=vertical;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6bElBCoA6Ie8R9PsLFSR-2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="351" y="1984" />
              </Array>
              <mxPoint x="592" y="1984" as="sourcePoint" />
              <mxPoint x="110" y="1984" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="6bElBCoA6Ie8R9PsLFSR-67" parent="c8QhS_rYeERu61ENH2r2-0" style="ellipse;aspect=fixed;fillColor=light-dark(#333333,#cccccc);align=center;verticalAlign=middle;fontColor=light-dark(#FFFFFF,#333333);fontSize=12;" value="23" vertex="1">
          <mxGeometry height="20" width="20" x="582" y="1974" as="geometry" />
        </mxCell>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

---

## 5. Important Design Decisions, Alternatives & Assumptions

| Decision / Alternative | Selected Option | Justification |
|---|---|---|
| **Authentication Authority** | Core Service as Identity Provider | Centralizes user identity in `core_db`. Downstream services (Ticketing, Notifications) decode the stateless JWT token without making synchronous HTTP calls back to Core on every request. |
| **Password Hashing** | BCrypt (work factor 12) | Native, robust support in Spring Security (`BCryptPasswordEncoder`). Computationally expensive enough to resist brute-force/dictionary attacks. |
| **Immediate Session Token** | Issue JWT directly upon 201 Created | Eliminates the need for the frontend to perform a redundant secondary `POST /login` immediately after registration. |
| **Dedicated Identity Service vs. Core** | Embedded in Core Service | Having an extra 5th microservice just for auth introduces unnecessary network hops and container overhead for the scope of the project. |
| **Role Assignment** | Hardcoded to `passenger` | Prevents privilege escalation. Staff credentials must be seeded directly into the database. |
| **Unresolved / Deferred Decisions** | Password Reset & Email Verification | Intentionally out of scope for the MVP per `.ai/steering/principles.md`. |

---

## 6. Failure Handling, Security & Consistency Considerations

1. **Security & Privacy (RNF-009):**
   - **Zero Plaintext Leakage:** Passwords are never logged, stored in plaintext, or serialized in HTTP response DTOs (`UserSummaryDto` explicitly omits `passwordHash`).
   - **Token Integrity:** JWT tokens are signed using HMAC-SHA256 with an injected environment secret (`JWT_SECRET`). Tokens expire strictly after **24 hours**.
   - **Input Sanitization:** The `name` field is constrained to 100 characters and email is lowercased/trimmed, preventing cross-site scripting (XSS) and injection attempts.

2. **Concurrency & Race Conditions:**
   - In the event of two concurrent registration requests with the same email, the database unique index `idx_users_email_unique` acts as the source of truth. The second insert fails with `DataIntegrityViolationException`, which the `@ControllerAdvice` maps to HTTP `409 Conflict`.

3. **Fault Tolerance & Graceful Degradation (RNF-003):**
   - If PostgreSQL is temporarily unreachable, Spring Boot's global exception handler returns HTTP `503 Service Unavailable`.
   - Public network and timetable endpoints (`/api/v1/lines`, `/api/v1/schedules`) run in separate transactional read queries and do not require user account tables.


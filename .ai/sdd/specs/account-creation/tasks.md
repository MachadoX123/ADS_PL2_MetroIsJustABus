# Implementation & Validation Tasks: User Account Creation

**Feature Name:** User Account Creation  
**Directory:** `.ai/sdd/specs/account-creation/tasks.md`  
**SDLC Phase:** PL6 — Part 4: Task Decomposition (Preparation for PL7)  
**Status:** Approved for Implementation in PL7

---

## 1. Task Dependency & Execution Graph

```drawio
<mxfile>
  <diagram id="kLTt8qcbZKPOVtilv_uG" name="Page-1">
    <mxGraphModel dx="2" dy="1" grid="0" gridSize="10" guides="1" tooltips="0" connect="0" arrows="0" fold="0" page="0" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="cgn7Z16QkcBhOQLz7H1r-0" />
        <mxCell id="cgn7Z16QkcBhOQLz7H1r-1" parent="cgn7Z16QkcBhOQLz7H1r-0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;flowchart TD\n    subgraph BACKEND[\&quot;Backend Core Service (Java 21 / Spring Boot 3)\&quot;]\n        T01[\&quot;TASK-ACC-01: Flyway DB Migration (users table)\&quot;]\n        T02[\&quot;TASK-ACC-02: JPA User Entity &amp; Repository\&quot;]\n        T03[\&quot;TASK-ACC-03: Security Config &amp; JwtTokenProvider\&quot;]\n        T04[\&quot;TASK-ACC-04: DTOs &amp; Global Exception Handler\&quot;]\n        T05[\&quot;TASK-ACC-05: AuthService Implementation\&quot;]\n        T06[\&quot;TASK-ACC-06: AuthController REST Endpoint\&quot;]\n        T07[\&quot;TASK-ACC-07: Backend Unit &amp; Integration Tests\&quot;]\n\n        T01 --&gt; T02\n        T02 --&gt; T05\n        T03 --&gt; T05\n        T04 --&gt; T05\n        T05 --&gt; T06\n        T06 --&gt; T07\n    end\n\n    subgraph FRONTEND[\&quot;Frontend Web Application (React 19 + TypeScript)\&quot;]\n        T08[\&quot;TASK-ACC-08: Auth State &amp; TanStack Query Hook\&quot;]\n        T09[\&quot;TASK-ACC-09: Register View &amp; Zod Form UI\&quot;]\n\n        T06 --&gt; T08\n        T08 --&gt; T09\n    end\n\n    subgraph SYSTEM[\&quot;System-Level Validation\&quot;]\n        T10[\&quot;TASK-ACC-10: End-to-End Playwright Acceptance Tests\&quot;]\n\n        T07 --&gt; T10\n        T09 --&gt; T10\n    end&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="ovQle94iQ3cqmAQ056ag-0">
          <mxCell connectable="0" parent="cgn7Z16QkcBhOQLz7H1r-1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Backend Core Service (Java 21 / Spring Boot 3)" mermaidId="n:BACKEND" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Backend Core Service (Java 21 / Spring Boot 3)" id="cgn7Z16QkcBhOQLz7H1r-2">
          <mxCell parent="ovQle94iQ3cqmAQ056ag-0" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="565" width="1373" x="508" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-01: Flyway DB Migration (users table)" mermaidId="n:T01" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-01: Flyway DB Migration (users table)" id="cgn7Z16QkcBhOQLz7H1r-3">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="402" x="936" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-02: JPA User Entity &amp; Repository" mermaidId="n:T02" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-02: JPA User Entity &amp; Repository" id="cgn7Z16QkcBhOQLz7H1r-4">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="365" x="954" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-03: Security Config &amp; JwtTokenProvider" mermaidId="n:T03" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-03: Security Config &amp; JwtTokenProvider" id="cgn7Z16QkcBhOQLz7H1r-5">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="418" x="486" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-04: DTOs &amp; Global Exception Handler" mermaidId="n:T04" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-04: DTOs &amp; Global Exception Handler" id="cgn7Z16QkcBhOQLz7H1r-6">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="401" x="35" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-05: AuthService Implementation" mermaidId="n:T05" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-05: AuthService Implementation" id="cgn7Z16QkcBhOQLz7H1r-7">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="365" x="513" y="253" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-06: AuthController REST Endpoint" mermaidId="n:T06" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-06: AuthController REST Endpoint" id="cgn7Z16QkcBhOQLz7H1r-8">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="374" x="508" y="357" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-07: Backend Unit &amp; Integration Tests" mermaidId="n:T07" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-07: Backend Unit &amp; Integration Tests" id="cgn7Z16QkcBhOQLz7H1r-9">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-2" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="397" x="507" y="486" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T01-&gt;T02#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-18">
          <mxCell edge="1" parent="cgn7Z16QkcBhOQLz7H1r-2" source="cgn7Z16QkcBhOQLz7H1r-3" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="cgn7Z16QkcBhOQLz7H1r-4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T02-&gt;T05#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=1;entryY=0.11;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-19">
          <mxCell edge="1" parent="cgn7Z16QkcBhOQLz7H1r-2" source="cgn7Z16QkcBhOQLz7H1r-4" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=1;entryY=0.11;" target="cgn7Z16QkcBhOQLz7H1r-7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1137" y="228" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T03-&gt;T05#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-20">
          <mxCell edge="1" parent="cgn7Z16QkcBhOQLz7H1r-2" source="cgn7Z16QkcBhOQLz7H1r-5" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="cgn7Z16QkcBhOQLz7H1r-7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T04-&gt;T05#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0;entryY=0.11;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-21">
          <mxCell edge="1" parent="cgn7Z16QkcBhOQLz7H1r-2" source="cgn7Z16QkcBhOQLz7H1r-6" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0;entryY=0.11;" target="cgn7Z16QkcBhOQLz7H1r-7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="236" y="228" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T05-&gt;T06#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-22">
          <mxCell edge="1" parent="cgn7Z16QkcBhOQLz7H1r-2" source="cgn7Z16QkcBhOQLz7H1r-7" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="cgn7Z16QkcBhOQLz7H1r-8">
            <mxGeometry relative="1" as="geometry">
### TASK-ACC-04: DTOs & Global Exception Handler

- **Type:** Implementation (API Contracts / Backend)

- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/dto/`, `.../exception/`

- **Traceability:** `REQ-ACC-01`, `REQ-ACC-03`, `REQ-ACC-04`, `REQ-ACC-07`, `Scenario 2`, `Scenario 3`, `Scenario 4`

- **Dependencies:** None

- **Actionable Description:**

  1. Implement `RegisterRequestDto`:

```

- `@NotBlank(message = "Email is required") @Email(message = "Invalid email address format") String email`
- `@NotBlank(message = "Password is required") @Size(min = 8, message = "Password must be at least 8 characters long") String password`
- `@Size(max = 100, message = "Name must not exceed 100 characters") String name`

```

  2. Implement `RegisterResponseDto(UserSummaryDto user, String token)`.
  3. Implement `UserSummaryDto(String id, String email, String name, String role, Instant createdAt)` ensuring `passwordHash` is excluded.

  4. Implement `ApiErrorResponse(ErrorDetails error)` matching `{ "error": { "code": "...", "message": "..." } }`.

  5. Implement `@ControllerAdvice GlobalExceptionHandler`:

```

- Map `MethodArgumentNotValidException` to HTTP 400 with code `VALIDATION_ERROR` (`Scenario 3` and `Scenario 4`).
- Map `EmailAlreadyExistsException` and `DataIntegrityViolationException` to HTTP 409 with code `EMAIL_ALREADY_EXISTS` (`Scenario 2`).

```

- **Verifiable Completion Condition:**
  Unit tests verify that validation failures produce HTTP 400 and duplicate email exceptions produce HTTP 409 matching the exact error envelope.

        <UserObject label="TASK-ACC-08: Auth State &amp; TanStack Query Hook" mermaidId="n:T08" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-08: Auth State &amp; TanStack Query Hook" id="cgn7Z16QkcBhOQLz7H1r-11">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-10" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="408" x="35" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-09: Register View &amp; Zod Form UI" mermaidId="n:T09" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-09: Register View &amp; Zod Form UI" id="cgn7Z16QkcBhOQLz7H1r-12">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-10" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="367" x="56" y="174" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T08-&gt;T09#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-24">
          <mxCell edge="1" parent="cgn7Z16QkcBhOQLz7H1r-10" source="cgn7Z16QkcBhOQLz7H1r-11" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="cgn7Z16QkcBhOQLz7H1r-12">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="System-Level Validation" mermaidId="n:SYSTEM" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="System-Level Validation" id="cgn7Z16QkcBhOQLz7H1r-13">
          <mxCell parent="ovQle94iQ3cqmAQ056ag-0" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="124" width="518" x="467" y="734" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="TASK-ACC-10: End-to-End Playwright Acceptance Tests" mermaidId="n:T10" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="TASK-ACC-10: End-to-End Playwright Acceptance Tests" id="cgn7Z16QkcBhOQLz7H1r-14">
          <mxCell parent="cgn7Z16QkcBhOQLz7H1r-13" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="54" width="448" x="35" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T06-&gt;T08#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.81;entryX=0.99;entryY=0;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-15">
          <mxCell edge="1" parent="ovQle94iQ3cqmAQ056ag-0" source="cgn7Z16QkcBhOQLz7H1r-8" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.81;entryX=0.99;entryY=0;" target="cgn7Z16QkcBhOQLz7H1r-11">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="636" y="446" />
                <mxPoint x="636" y="471" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T07-&gt;T10#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=1;entryY=0.06;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-16">
          <mxCell edge="1" parent="ovQle94iQ3cqmAQ056ag-0" source="cgn7Z16QkcBhOQLz7H1r-9" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=1;entryY=0.06;" target="cgn7Z16QkcBhOQLz7H1r-14">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1213" y="575" />
                <mxPoint x="1213" y="600" />
                <mxPoint x="1213" y="652" />
                <mxPoint x="1213" y="704" />
                <mxPoint x="1213" y="729" />
                <mxPoint x="1213" y="754" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:T09-&gt;T10#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0;entryY=0.06;" mermaidBaseValue="" id="cgn7Z16QkcBhOQLz7H1r-17">
          <mxCell edge="1" parent="ovQle94iQ3cqmAQ056ag-0" source="cgn7Z16QkcBhOQLz7H1r-12" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0;entryY=0.06;" target="cgn7Z16QkcBhOQLz7H1r-14">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="249" y="704" />
                <mxPoint x="249" y="729" />
                <mxPoint x="249" y="754" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

---

## 2. Detailed Task Specifications

### TASK-ACC-01: Flyway Database Migration for `users` Table

- **Type:** Implementation (Database / Backend)
- **Repository Area:** `services/core/src/main/resources/db/migration/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-02`, `REQ-ACC-05`, `Scenario 1`, `Scenario 2`
- **Dependencies:** None
- **Actionable Description:**  
  Create Flyway migration file `V1__create_users_table.sql` on `core_db` defining the `users` table:
  - `id VARCHAR(36) PRIMARY KEY` (cuid)
  - `email VARCHAR(255) NOT NULL`
  - `password_hash VARCHAR(255) NOT NULL`
  - `name VARCHAR(100)`
  - `role VARCHAR(30) NOT NULL DEFAULT 'passenger'`
  - `created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`  
    Add a unique case-insensitive index on email: `CREATE UNIQUE INDEX idx_users_email_unique ON users(LOWER(email));`.
- **Verifiable Completion Condition:**  
  Database migration runs successfully on PostgreSQL 16 container (`core_db`); table and index verified via `\d users`.

---

### TASK-ACC-02: User JPA Entity and Repository

- **Type:** Implementation (Backend Domain)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/domain/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-06`
- **Dependencies:** `TASK-ACC-01`
- **Actionable Description:**  
  Implement the `User` JPA entity matching the `users` schema from `design.md` Section 2.2 (`id`, `email`, `passwordHash`, `name`, `role`, `createdAt`, `updatedAt`). Implement `UserRepository` extending `JpaRepository<User, String>` with the method:  
  `Optional<User> findByEmailIgnoreCase(String email)`.
- **Verifiable Completion Condition:**  
  Spring Data JPA repository test (`@DataJpaTest`) persists and retrieves a `User` entity by email ignoring case.

---

### TASK-ACC-03: Security Configuration & JWT Token Provider

- **Type:** Implementation (Security / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/security/`
- **Traceability:** `REQ-ACC-05`, `REQ-ACC-07`, `RNF-009`
- **Dependencies:** None (can proceed in parallel with TASK-ACC-01)
- **Actionable Description:**
  1. Configure `PasswordEncoder` bean using `BCryptPasswordEncoder(12)`.
  2. Implement `JwtTokenProvider` generating signed JWT tokens with HMAC-SHA256 (`JWT_SECRET`).
  3. Include standard claims: `sub` (user id cuid), `role` (`passenger`), `iat`, and `exp` set strictly to **24 hours**.
  4. Configure Spring Security filter chain to permit unauthenticated access to `POST /api/v1/auth/register` and public timetable endpoints (`GET /api/v1/lines`).
- **Verifiable Completion Condition:**  
  Unit tests verify password matching with BCrypt and that generated JWT tokens decode correctly with expected claims and 24-hour expiration.

---

### TASK-ACC-04: DTOs & Global Exception Handler

- **Type:** Implementation (API Contracts / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/dto/`, `.../exception/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-03`, `REQ-ACC-04`, `REQ-ACC-07`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** None
- **Actionable Description:**  
  In direct alignment with `design.md` Section 2.3 and `requirements.md` Section 4 & 5:
  1. Implement `RegisterRequestDto`:
     - `@NotBlank(message = "Email is required") @Email(message = "Invalid email address format") String email`
     - `@NotBlank(message = "Password is required") @Size(min = 8, message = "Password must be at least 8 characters long") String password`
     - `@Size(max = 100, message = "Name must not exceed 100 characters") String name`
  2. Implement `RegisterResponseDto(UserSummaryDto user, String token)`.
  3. Implement `UserSummaryDto(String id, String email, String name, String role, Instant createdAt)` ensuring `passwordHash` is excluded.
  4. Implement `ApiErrorResponse(ErrorDetails error)` matching `{ "error": { "code": "...", "message": "..." } }`.
  5. Implement `@ControllerAdvice GlobalExceptionHandler`:
     - Map `MethodArgumentNotValidException` to HTTP 400 with code `VALIDATION_ERROR` (`Scenario 3` and `Scenario 4`).
     - Map `EmailAlreadyExistsException` and `DataIntegrityViolationException` to HTTP 409 with code `EMAIL_ALREADY_EXISTS` (`Scenario 2`).
- **Verifiable Completion Condition:**  
  Unit tests verify that validation failures produce HTTP 400 and duplicate email exceptions produce HTTP 409 matching the exact error envelope.

---

### TASK-ACC-05: AuthService Implementation

- **Type:** Implementation (Business Logic / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/service/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-02`, `REQ-ACC-05`, `REQ-ACC-06`, `REQ-ACC-07`, `REQ-ACC-09`
- **Dependencies:** `TASK-ACC-02`, `TASK-ACC-03`, `TASK-ACC-04`
- **Actionable Description:**  
  Implement `AuthService.register(RegisterRequestDto dto)` following the logic defined in `design.md` Section 4:
  1. Normalize email: `String normalizedEmail = dto.email().trim().toLowerCase();` (`REQ-ACC-09`).
  2. Check existing email: if `userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()`, throw `EmailAlreadyExistsException` (`REQ-ACC-02`).
  3. Hash password using `passwordEncoder.encode(dto.password())` (`REQ-ACC-05`).
  4. Generate a `cuid` string for user ID.
  5. Instantiate `User` with `role = "passenger"` (ignore/disallow external role inputs) (`REQ-ACC-06`).
  6. Persist user via `userRepository.save(user)`.
  7. Generate JWT token via `jwtTokenProvider.generateToken(user)` (`REQ-ACC-07`).
  8. Return `RegisterResponseDto(userSummary, token)`.
- **Verifiable Completion Condition:**  
  Unit tests with mocks pass covering happy path (201), duplicate email exception (409), and role restriction.

---

### TASK-ACC-06: AuthController REST Endpoint

- **Type:** Implementation (API Endpoint / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/controller/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-07`, `Scenario 1`
- **Dependencies:** `TASK-ACC-05`
- **Actionable Description:**  
  Create `AuthController` exposing:
  `POST /api/v1/auth/register` with `@Valid @RequestBody RegisterRequestDto dto`.
  Return `ResponseEntity.status(HttpStatus.CREATED).body(responseDto)`.
- **Verifiable Completion Condition:**  
  Spring MVC test verifies `POST /api/v1/auth/register` is reachable and returns HTTP 201 with body matching `RegisterResponseDto`.

---

### TASK-ACC-07: Backend Unit & Integration Tests

- **Type:** Validation (Testing / Backend)
- **Repository Area:** `services/core/src/test/java/com/metroisjustabus/core/`
- **Traceability:** `REQ-ACC-01` through `REQ-ACC-09`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** `TASK-ACC-06`
- **Actionable Description:**  
  Write automated tests using `@SpringBootTest` and `MockMvc` with Testcontainers PostgreSQL:
  1. `testSuccessfulRegistration()`: asserts HTTP 201, user profile, valid JWT, password omitted (`Scenario 1`).
  2. `testDuplicateEmailConflict()`: registers user, then registers second user with uppercase email; asserts HTTP 409 and `EMAIL_ALREADY_EXISTS` (`Scenario 2`).
  3. `testShortPasswordValidation()`: submits password < 8 chars; asserts HTTP 400 and `VALIDATION_ERROR` (`Scenario 3`).
  4. `testInvalidEmailFormat()`: submits malformed email; asserts HTTP 400 and `VALIDATION_ERROR` (`Scenario 4`).
- **Verifiable Completion Condition:**  
  `./mvnw test` executes with 100% pass rate on auth integration tests.

---

### TASK-ACC-08: Frontend Auth Store & API Mutation Hook

- **Type:** Implementation (Frontend Data Layer)
- **Repository Area:** `frontend/src/features/auth/`
- **Traceability:** `REQ-ACC-07`, `Scenario 1`
- **Dependencies:** `TASK-ACC-06`
- **Actionable Description:**
  1. Implement Zustand store `useAuthStore` managing `token: string | null`, `user: UserSummary | null`, and `isAuthenticated: boolean`.
  2. Implement TanStack Query mutation hook `useRegisterMutation()` calling `POST /api/v1/auth/register` via Axios/Fetch.
  3. On success, store the JWT in `useAuthStore` (and local storage/cookies) and navigate to dashboard.
- **Verifiable Completion Condition:**  
  Frontend unit test verifies state transitions from unauthenticated to authenticated upon successful mock API response.

---

### TASK-ACC-09: React Registration View & Form Component

- **Type:** Implementation (Frontend UI)
- **Repository Area:** `frontend/src/pages/Register.tsx`, `frontend/src/features/auth/RegisterForm.tsx`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-03`, `REQ-ACC-04`, `RNF-012`
- **Dependencies:** `TASK-ACC-08`
- **Actionable Description:**
  1. Build registration view using Tailwind CSS + shadcn/ui components (`Input`, `Button`, `Alert`).
  2. Configure React Hook Form with Zod resolver enforcing client-side validation rules.
  3. Render inline error messages when client validation fails.
  4. Render API error banners when the backend returns 409 (`EMAIL_ALREADY_EXISTS`) or 400.
  5. Add loading state to the submit button during submission.
- **Verifiable Completion Condition:**  
  User can navigate to `/register`, input details, observe client validation live, submit, and transition to authenticated UI state.

---

### TASK-ACC-10: End-to-End Acceptance Tests (Playwright)

- **Type:** Validation (System / E2E Testing)
- **Repository Area:** `tests/e2e/auth-register.spec.ts`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-08`, `Scenario 1`, `Scenario 2`, `Scenario 5`
- **Dependencies:** `TASK-ACC-07`, `TASK-ACC-09`
- **Actionable Description:**  
  Implement Playwright E2E test suite running against the containerized stack:
  1. **E2E-01:** Visitor loads `/lines` and views timetables without logging in (`REQ-ACC-08`, `Scenario 5`).
  2. **E2E-02:** Visitor navigates to `/register`, registers with unique credentials, is redirected, and sees their name in the dashboard navbar (`REQ-ACC-01`, `Scenario 1`).
  3. **E2E-03:** Visitor attempts to register with the same email again, asserting that the alert _"An account with this email address already exists."_ appears (`Scenario 2`).
- **Verifiable Completion Condition:**  
  `npx playwright test auth-register.spec.ts` executes in headless browser and passes 100% in the CI/CD pipeline.

---

## 3. Explicitly Deferred / Blocked Tasks (Out of Scope for MVP)

The following items are documented as **unresolved / deferred** to prevent silent assumptions:

| Deferred Item                           | Reason                                                                           | Status                   |
| --------------------------------------- | -------------------------------------------------------------------------------- | ------------------------ |
| **Password Reset / Forgot Password**    | Not specified in project statement; deferred per `.ai/steering/principles.md`.   | **Deferred** to post-MVP |
| **Email Verification Link Loop**        | Requires active email delivery pipeline; deferred to avoid blocking PL7 on SMTP. | **Deferred**             |
| **Social Login (Google / Apple OAuth)** | Third-party dependency violating self-hosted requirement.                        | **Rejected**             |
| **Account Soft Deletion API**           | Requires integration with historical validation data retention policies.         | **Deferred**             |

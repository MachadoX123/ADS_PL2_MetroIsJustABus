# Proposal: Network Line and Stop Consultation

## Why

Passengers need to explore the MetroIsJustABus transit network to plan their journeys. The ability to consult available bus lines, view line details with their ordered sequence of stops, and discover which lines serve specific stops is foundational for passenger journey planning and system usability. This feature enables unauthenticated access to public network information as specified in the project requirements (RF-001, RF-002, RF-003, RF-012).

The project statement explicitly requires: _"Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips."_ (Technical Description). This proposal addresses the core network consultation capability.

## What Changes

- Introduce read-only endpoints for line and stop consultation
- Implement data models for lines, stops, and their relationships
- Create API contracts following REST conventions at `/api/v1/lines` and `/api/v1/stops`
- Add ordered stop sequence preservation for each line
- Enable unauthenticated access to network information (per AS-19)

## Capabilities

### New Capabilities
- `network-consultation`: Core capability for consulting bus network lines and stops. Covers requirements RF-001, RF-002, RF-003, and RF-012 from the project baseline. This capability will own all network information consultation requirements including lines, stops, and their relationships.

### Modified Capabilities
*No existing capabilities are being modified. This is a new feature area.*

## Impact

- **Core Service**: New endpoints and data access layer
- **Web App**: New UI components for network browsing
- **Database**: New tables for lines and stops (core_db)
- **API Gateway**: New route configurations for `/api/v1/lines/*` and `/api/v1/stops/*`

OUT OF SCOPE:
- Schedule and planned trip consultation (separate capability)
- Disruption information display (separate capability)
- Staff management of lines/stops (separate capability)
- Real-time GPS tracking (per AS-04)

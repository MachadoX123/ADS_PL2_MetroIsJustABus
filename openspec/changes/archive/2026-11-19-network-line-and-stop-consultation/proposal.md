# Proposal: Network Line and Stop Consultation

## Why

Passengers need to explore the MetroIsJustABus transit network to plan their journeys. The ability to consult available bus lines, view line details with their ordered sequence of stops, discover which lines serve specific stops, and consult schedules and planned trips is foundational for passenger journey planning and system usability. This feature enables unauthenticated access to public network information as specified in the project requirements (RF-001, RF-002, RF-003, RF-004, RF-005, RF-006, RF-012).

The project statement explicitly requires: _"Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips."_ (Technical Description). This proposal addresses the complete network consultation capability including schedule and trip information.

## What Changes

- Introduce read-only endpoints for line, stop, schedule, and planned trip consultation
- Implement data models for lines, stops, schedules, planned trips, and their relationships
- Create API contracts following REST conventions at `/api/v1/lines`, `/api/v1/stops`, and `/api/v1/lines/{lineId}/schedules`
- Add ordered stop sequence preservation for each line
- Enable unauthenticated access to network information (per AS-19)
- Support schedule variation by day of week and operational conditions (per RF-005)

## Capabilities

### New Capabilities
- `network-consultation`: Core capability for consulting bus network lines, stops, schedules, and planned trips. Covers requirements RF-001, RF-002, RF-003, RF-004, RF-005, RF-006, and RF-012 from the project baseline. This capability will own all network information consultation requirements including lines, stops, schedules, trips, and their relationships.

### Modified Capabilities
*No existing capabilities are being modified. This is a new feature area.*

## Impact

- **Core Service**: New endpoints and data access layer for lines, stops, schedules, and planned trips
- **Web App**: New UI components for network browsing including schedule information
- **Database**: New tables for lines, stops, schedules, and planned trips (core_db)
- **API Gateway**: New route configurations for `/api/v1/lines/*`, `/api/v1/stops/*`, and `/api/v1/lines/{lineId}/schedules/*`

OUT OF SCOPE:
- Disruption information display (separate capability)
- Staff management of lines/stops/schedules (separate capability)
- Real-time GPS tracking (per AS-04)

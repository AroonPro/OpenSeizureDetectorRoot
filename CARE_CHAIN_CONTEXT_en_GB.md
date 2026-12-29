# Care-chain context (en_GB)

Purpose: capture the intended local response context for OpenSeizureDetector
alerts. This is planning context, not medical advice.

## Local follow-up model (NL example)

When OSD detects a possible tonic-clonic seizure, a positive alert can trigger
nearby follow-up in the neighbourhood. In the Netherlands, a local care/security
team (e.g. Buurtzorg or equivalent local service) may combine:

1. District nursing (medical triage/care)
2. Building security (safe access/building)
3. Personal security (personal safety)
4. Emergency response/BHV (first aid/basic life support)

This can reduce response time by using one nearby local team.

## Chains that may be relieved (with Home Assistant integration)

When combined with Home Assistant (local sensors/automation, verification,
targeted alerting), this may reduce load on:

- 112/ambulance dispatch (fewer unnecessary or poorly targeted call-outs)
- GP/out-of-hours GP services
- Emergency department/hospital admissions
- Informal carers/family continuous monitoring burden
- Alarm-centre/security escalation where building/personal alarms are integrated

## Privacy and safety

This also touches loneliness and risk of being alone after an event, but privacy
is a concern. Use privacy-by-design:

- Process locally where possible (OSD/Home Assistant).
- Share only what is needed for the alert/response.
- Use explicit consent and minimal data.
- Avoid continuous surveillance; prefer event-driven alerts.
- Keep audit/debug data proportional and protected.

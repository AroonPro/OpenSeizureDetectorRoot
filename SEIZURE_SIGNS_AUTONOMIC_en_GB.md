# Seizure signs: autonomic/HR/SpO2 notes (en_GB)

Purpose: practical reference for OpenSeizureDetector tuning and UI/debug text.
This is not medical advice or a diagnostic rule.

## WHO (general)

- WHO paediatric emergency triage/assessment/treatment (ETAT): pulse oximetry is
  recommended for children with emergency signs. Oxygen is recommended at
  SpO2 < 90% when there is only respiratory distress; with other ETAT emergency
  signs, oxygen therapy is recommended at SpO2 < 94%. (WHO, 2016)
- WHO epilepsy manual: in a generalised tonic-clonic seizure, breathing stops in
  the tonic phase and the patient may become cyanotic. (WHO SEARO, Manual for
  Physicians: Epilepsy)

## Clinical literature (more specific than WHO)

- Autonomic signs are common in epileptic seizures. Sympathetic activation may
  cause tachycardia, tachypnoea, blood pressure rise, pupil dilatation,
  sweating/flushing.
- Ictal tachycardia is frequent (~80-100% in reviewed studies) and is a hallmark
  of convulsive seizures (focal-to-bilateral tonic-clonic and generalised
  tonic-clonic seizures). It is more common in temporal than extratemporal
  seizures.
- Peri-ictal hypoxaemia/desaturation is especially reported in convulsive
  seizures (FBTCS/GTCS). Longer SpO2 < 90% desaturation duration is associated
  with potentially high-risk arrhythmias in reported cohorts.
- Ictal central apnoea can occur (more often focal/temporal) and prolonged apnoea
  (>60 s) may be associated with severe hypoxaemia.
- "Hyperarousal" is not a standard WHO term in this context; literature usually
  describes sympathetic/autonomic arousal around seizures.

## Frontal focal epilepsy and missed seizures (false negatives)

- Autonomic signs can occur in frontal focal seizures, but autonomic
  manifestations are generally less prominent/consistent than in temporal lobe
  seizures.
- Ictal tachycardia may occur, but is more common in temporal than extra-temporal
  seizures.
- Frontal seizures can be brief, nocturnal and hypermotor; HR rise can be
  non-specific (movement/arousal) and SpO2 may not clearly fall.
- Therefore HR/SpO2-only detection may miss frontal non-convulsive seizures.
  Movement/accelerometer pattern, context (night/hypermotor), and careful
  false-negative review remain important.

## Tonic-clonic / FBTCS false-negative tuning (safety note)

- Missed tonic-clonic / focal-to-bilateral tonic-clonic seizures (false negatives)
  are high risk. Any threshold change must be reviewed against real missed-event
  data (time, HR, SpO2, movement, alarmCause) before deployment.
- Relevant signals: sustained movement/convulsive pattern, ictal tachycardia,
  peri-ictal desaturation/apnoea, post-ictal autonomic change. Absence of SpO2
  data must not be treated as normal.
- Do not "tune" by guessing thresholds; capture false-negative episodes with
  timestamps and sensor values, then adjust one parameter at a time and re-test.

## OSD tuning notes

- Do not require SpO2 for alarm when SpO2 data is unavailable/unreliable.
- Treat missing SpO2 as "unknown", not "normal".
- Keep HR/O2 thresholds configurable and visible in alarmCause/debug.
- Prefer non-proprietary SpO2/HR sources (watch sensors / Health Services;
  Health Connect fallback) for portable behaviour.

## Sources

- WHO. Paediatric emergency triage, assessment and treatment. 2016.
  https://iris.who.int/server/api/core/bitstreams/da37621b-f9ac-4392-9631-718b3d6b253d/content
- WHO SEARO. Manual for Physicians: Epilepsy.
  https://iris.who.int/bitstream/handle/10665/205014/B0769.pdf?sequence=1
- Sequeira et al. The autonomic signatures of epilepsy: diagnostic clues and
  novel treatment avenues. Clin Auton Res. 2019.
  https://link.springer.com/article/10.1007/s10286-019-00603-1
- Vilella et al. Ictal autonomic changes as a tool for seizure detection: a
  systematic review. Clin Auton Res. 2019. https://pmc.ncbi.nlm.nih.gov/articles/PMC6459795/
- Park et al. Potentially high-risk cardiac arrhythmias... periictal hypoxemia.
  Epilepsia. 2017. https://onlinelibrary.wiley.com/doi/10.1111/epi.13934
- Lacuey et al. The incidence and significance of peri-ictal apnea in epileptic
  seizures. Epilepsia. 2018. https://pmc.ncbi.nlm.nih.gov/articles/PMC6103445/
- Eggleston et al. Ictal tachycardia: The head-heart connection. Seizure. 2014.
  https://pubmed.ncbi.nlm.nih.gov/24698385/

# Observer view (user interface)

A Swing window that shows the taxi simulation from an observer's point of view, with three requests arriving one after another.

## Run

Requires Java 21.

```bash
bash ./gradlew -I observer.gradle runObserver
```

On macOS with Homebrew, if the default Java is older:

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home bash ./gradlew -I observer.gradle runObserver
```

## What it shows

1. **Waiting** until the first request.
2. **Collecting requests**: three requests arrive at 5, 8 and 11 s. A 15 s collection timer starts with the first one. The table shows fare, time and fare per minute.
3. The agent selects a request with its `revenue_maximization` strategy (highest fare per service time).
4. **To pickup**, **On board** and **Complete**: only the selected request stays. The map zooms to its route and the side panel shows one card with fare, trip time, a countdown, the pickup and drop-off streets and a route progress bar.

Stages are joined by animated transitions.

## Logs

Press the round **Logs** button at the bottom left of the map to open the panel. The button then sits on the top edge of the panel and shows a down arrow; press it to close the panel. The panel lists what happens during the run, with the simulation time. Scroll over it to read older lines.

| Type | What it records |
|---|---|
| `message` | What the taxi agent receives (`request_transportation`, `request_estimate`, `timer_expired`) |
| `belief` | Changes of `collection_state`, `selected_customer`, `taxi_state`, `earned_income`, and the end of a route |
| `action` | Actions the agent asks the environment to do, and whether they succeeded |
| `print` | The agent's `.print` output and Jason warnings |

It only reads the run; agent behaviour is the same.

## Files

| File | Role |
|---|---|
| `autonomous_taxi_observer.mas2j` | MAS definition for the observer run |
| `observer.gradle` | Adds the `runObserver` task without editing `build.gradle` |
| `src/agt/taxi_observer.asl` | Includes `taxi.asl` with no synthetic estimate seed |
| `src/env/infra/controller/ObserverTaxiEnvironment.java` | Same simulation setup with three requests and the observer window |
| `src/env/infra/view/ObserverModel.java` | State the view reads (trips, events, stage) |
| `src/env/infra/view/ObserverPanel.java` | Drawing and transitions |
| `src/env/infra/view/ObserverWindow.java` | Window setup |
| `src/env/infra/view/EventLog.java` | The list of logged events |
| `src/env/infra/controller/LoggingAgArch.java` | Watches the agent's messages and beliefs |

No existing project file is changed; `./gradlew run` behaves as before.

## Notes

- Display only: the view holds each stage for at least 1.4 s, so it can lag the simulation slightly.
- The first request is picked up at the taxi's start node, so its *To pickup* stage takes 0 s in the simulation.
- Street names are read from `filtered_map.osm` (map data: OpenStreetMap contributors).
- There are no play or speed controls.

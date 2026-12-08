# Experimental Environment

## Release and scope

- Project baseline: V1.0 (intended release tag: `v1.0.0`)
- Integrated regression: 2026-12-07 (four lighting requests plus unsupported goal)
- Final operational reference regression: 2026-12-08 (Scenario 2, `/act`, four lighting requests, two accepted invocations, final reported LED state `off`)
- Complementary experiments E19 and E24: 2026-12-08
- Host operating system (reported): Ubuntu 22.04.5 LTS
- Container platform: `linux/amd64`
- Host architecture (`uname -m`): not separately recorded
- Default operational scenario: Scenario 2 (three TDs; 32 discovered facts)

This document records the versions and image references reported or inspected during the V1.0 experimental campaign. See [README.md](README.md), section 13, for validation coverage and limitations. It does not imply that the public release has already been created.

## Docker

- Docker Engine (reported): 29.10.1
- Docker Compose (reported): 5.8.1

## Container images

| Component | Configured image tag | Platform | Local image ID (short) | Effective runtime / software |
|---|---|---|---|---|
| JaCaMo | `jomifred/jacamo:1.1` | `linux/amd64` | `c6dd31babbe5` | OpenJDK 15-ea+31 |
| Node-RED | `nodered/node-red:4.1.0` | `linux/amd64` | `bc6a60b67ad4` | Node.js 20.19.4 |
| Mosquitto | `eclipse-mosquitto:2` | `linux/amd64` | `8c4aa03990b1` | Mosquitto 2.1.2 |

### Recorded repository digests

The following repository digests were provided from `docker image inspect` on 2026-12-08. They identify the published image references associated with the locally inspected images.

| Component | Repository digest reference |
|---|---|
| JaCaMo | `jomifred/jacamo@sha256:cc6d78e993fe87e977a0698fc55f3829c1d4a8fc92e25d57ef8de9ee1f85884f` |
| Node-RED | `nodered/node-red@sha256:da6ac47cce14ed8df7ceddc8a15c8f4c0a41e0836c4d6e68e7a6a82329305a6b` |
| Mosquitto | `eclipse-mosquitto@sha256:38c0da4f2ef84284d47b3b3eeea1cb3bdeabe81ee10caf0cd5c5ff61ee3ea408` |

The operational Compose configuration uses the tags in the table above. Tags may change over time; recording a digest does not itself pin the Compose configuration. For exact image reproduction, replace only the corresponding image references in a local Compose copy with the recorded repository digests and use the same `linux/amd64` platform, subject to registry availability. This digest-based Compose configuration has not been separately executed as part of the recorded campaign.

### JaCaMo

- Image: `jomifred/jacamo:1.1`
- Java runtime inside the container: OpenJDK 15-ea+31 (not the host Java installation).
- Components: Jason, CArtAgO and JaCaMo REST API.

### Node-RED

- Image: `nodered/node-red:4.1.0`
- Node.js: 20.19.4 (reported in the environment record).

### Mosquitto

- Image: `eclipse-mosquitto:2`
- Effective broker version: 2.1.2, verified inside the running container.
- Supported MQTT protocol versions: 3.1, 3.1.1 and 5.0.

The configured tag `2` and the effective broker version `2.1.2` are distinct. The attempt to use `eclipse-mosquitto:2.1.2` was unsuccessful in the experimental environment; the working tag `2` was restored. No claim is made about the availability of the version-specific tag on a remote registry.

### Verification commands

Run these commands from the project root to record the active environment. These commands inspect rather than update the installed images.

```bash
uname -m
docker --version
docker compose version
docker compose images
docker compose exec mas java -version
docker compose exec nodered node --version
docker compose exec mosquitto mosquitto -h
```

To obtain the full image ID and repository digests associated with each running service:

```bash
for service in mas nodered mosquitto; do
    container=$(docker compose ps -q "$service")
    image=$(docker inspect --format '{{.Image}}' "$container")
    printf '\n%s: %s\n' "$service" "$image"
    docker image inspect "$image" \
      --format '{{range .RepoDigests}}{{println .}}{{end}}'
done
```

## Python

| Component | Recorded version |
|---|---|
| Python | 3.10.12 |
| Paho MQTT | 1.6.1 |

Dependency file: [requirements.txt](requirements.txt). The Python scripts use the Paho 1.x callback interface; the dependency is deliberately pinned to the recorded version.

```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
python --version
python -m pip show paho-mqtt
```

A new clean virtual environment should be checked before public release. Do not commit the local `.venv` directory.

## ESP32 firmware

The firmware was used in the integrated experiments. Arduino IDE 2.3.11 is recorded in the latest snapshot. Exact board, FQBN, ESP32 core and library versions remain to be recorded; no versions are inferred.

| Component | Recorded version / model |
|---|---|
| Arduino IDE | 2.3.11 |
| ESP32 board | Not recorded |
| FQBN (Fully Qualified Board Name) | Not recorded |
| ESP32 Arduino Core | Not recorded |
| PubSubClient | Not recorded |
| ArduinoJson | Not recorded |
| WiFi | Provided by the ESP32 Arduino Core |

Use the Arduino IDE Boards Manager and Library Manager to record the installed versions and the actual board configuration. If Arduino CLI is available, the following commands assist with inspection:

```bash
arduino-cli version
arduino-cli core list
arduino-cli lib list
arduino-cli board list
```

Record the FQBN and relevant board compilation options used for the actual firmware build. Do not upgrade libraries solely to fill this record.

## Reproducibility notes

- The container platform and repository digests are recorded; the host architecture and exact firmware toolchain remain unconfirmed.
- Configure local credentials for Wi-Fi and MQTT without committing secrets, generated password files or Node-RED credential files.
- The three positive scenarios are preserved separately. Restore Scenario 2 and the `/act` endpoint after negative or synthetic experiments; do not leave the experimental `/test/act` endpoint enabled in the operational release.
- The final operational regression was recorded on 2026-12-08. Preserve the tested source revision and sanitized evidence. Repeat the regression after externalizing credentials and setting up a clean installation before public release.

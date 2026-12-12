# FerretIRC - Client Library

[libferretirc](https://git.shr4pnel.com/observer/-/packages/maven/com.shr4pnel:libferretirc/0.1.6) v0.1.6

___
![https://git.shr4pnel.com/observer/-/packages/maven/com.shr4pnel:libferretirc/0.1.6](https://img.shields.io/badge/com.shr4pnel.libferretirc-0.1.6-blue?style=plastic&logo=gitea&logoSize=auto&labelColor=232232&color=red) ![https://central.sonatype.com/artifact/com.shr4pnel/libferretirc/overview](https://img.shields.io/badge/maven%20central-0.1.6-blue?style=plastic&logo=apachemaven&logoColor=red&logoSize=auto&labelColor=232232&color=red)

An asynchronous, Kotlin based library for communication with IRC servers.

FerretIRC is actively in development, so some features have not yet been implemented. I am aiming for [RFC 2812](https://www.rfc-editor.org/info/rfc2812/) compliance, whilst also adopting modern standards created by server vendors as defined in [ircdocs](https://modern.ircdocs.horse/). 

Right now, it's in an experimental state. It can connect to a server with/without TLS, negotiate capabilities and send/receive hundreds of IRC messages and numerics. See the below table for specific information on supported IRC features.

libferretirc exposes a subscription based API which developers can use to manipulate and access a sealed hierarchy of IRC messages in a race-free and atomic manner that preserves message ordering across coroutines and collectors.

## Dependencies

- Java JRE/JDK 17 or newer

### Test Dependencies

- Docker, Podman or alternative container runtime
- See: https://java.testcontainers.org/supported_docker_environment/

### Running Tests

Use the gradle wrapper to start the test task, e.g.:

`./gradlew test`


## IRC Feature Support
###### (in progress) - not updated for 0.1.6 yet

### Messages


| IRC Message    | Supported?   |                                                                                                       Note |
|:---------------|--------------|-----------------------------------------------------------------------------------------------------------:|
| `CAP`          | &TildeTilde; |                                       Supports capability negotiation, but not cap-notify, NAK, NEW or DEL |
| `AUTHENTICATE` | &cross;      |                                                                                                            |
| `PASS`         | &TildeTilde; |                                                           Works, no support for err numerics 461, 462, 464 |
| `NICK`         | &TildeTilde; |                                                      Works, no support for err numerics 431, 432, 433, 436 |
| `USER`         | &TildeTilde; |                                                                Works, no support for err numerics 461, 462 |
| `PING`         | &check;      |                                                                                                            |
| `PONG`         | &check;      |                                                                                                            |
| `OPER`         | &TildeTilde; |                                                   Missing error numeric handling for 461, 464, 491 and 381 |
| `QUIT`         | &check;      |                                                                                                            |
| `ERROR`        | &check;      |                                                                                                            |
| `JOIN`         | &TildeTilde; | No support for channel modes or error numerics. See: [ircdocs](https://modern.ircdocs.horse/#join-message) |
| `PART`         | &TildeTilde; |                                                           Missing error numeric handling for 461, 403, 442 |
| `TOPIC`        | &TildeTilde; |                                                                Missing error numeric handling for 461, 403 |
| `NAMES`        | &cross;      |                                                                                                            |
| `LIST`         | &cross;      |                                                                                                            |
| `INVITE`       | &cross;      |                                                                                                            |
| `KICK`         | &cross;      |                                                                                                            |
| `MOTD`         | &cross;      |                                                                                                            |
| `VERSION`      | &check;      |                                                                                                            |
| `ADMIN`        | &cross;      |                                                        The numerics for this are implemented , coming soon |
| `CONNECT`      | &cross;      |                                                                                                            |
| `LUSERS`       | &check;      |                                                                                                            |
| `TIME`         | &check;      |                                                                                                            |
| `STATS`        | &TildeTilde; |                                                                                                            |
| `HELP`         | &cross;      |                                                                                                            |
| `INFO`         | &cross;      |                                                                                                            |
| `MODE`         | &cross;      |                                   Only the server message and its numerics are recognised, but not parsed. |
| `PRIVMSG`      | &TildeTilde; |                                                                                Needs mask support, working |
| `NOTICE`       | &cross;      |                                                                                                            |
| `WHO`          | &cross;      |                                                                                                            |
| `WHOIS`        | &cross;      |                                                                                                            |
| `WHOWAS`       | &cross;      |                                                                                                            |
| `KILL`         | &cross;      |                                                                                                            |
| `REHASH`       | &cross;      |                                                                                                            |
| `RESTART`      | &cross;      |                                                                                                            |
| `SQUIT`        | &cross;      |                                                                                                            |
| `AWAY`         | &cross;      |                                                                                                            |
| `LINKS`        | &cross;      |                                                                                                            |
| `USERHOST`     | &cross;      |                                                                                                            |
| `WALLOPS`      | &cross;      |                                                                                                            |

### Deprecated Messages

| IRC Message    | Supported?    | Note |
|:---------------|---------------|-----:|
| `SERVICE`      | &cross;       |      |
| `SERVLIST`     | &cross;       |      |
| `SQUERY`       | &cross;       |      |
| `TRACE`        | &cross;       |      |
| `DIE`          | &cross;       |      |
| `SUMMON`       | &cross;       |      |
| `USERS`        | &cross;       |      |
| `ISON`         | &cross;       |      |

### Capabilities

Capability negotiation is supported, but currently none change client behaviour. 

| IRC Cap          | Supported?       |
|------------------|------------------|
| SASL             | &cross;          |
| account-notify   | &cross;          |
| away-notify      | &cross;          |
| chghost          | &cross;          |
| setname          | &cross;          |
| extended-join    | &cross;          |
| invite-notify    | &cross;          |
| batch            | &cross;          |
| monitor          | &cross;          |
| message-tags     | &cross;          |
| standard-replies | &cross;          |
| echo-message     | &cross;          |
| multi-prefix     | &cross;          |

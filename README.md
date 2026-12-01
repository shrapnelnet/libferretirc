# FerretIRC - Client Library

libferretirc v0.1.5

[Maven Repo](https://central.sonatype.com/artifact/com.shr4pnel/libferretirc)

An asynchronous, Kotlin based library for communication with IRC servers.

FerretIRC is actively in development, so some features have not yet been implemented. I am aiming for [RFC 2812](https://www.rfc-editor.org/info/rfc2812/) compliance, whilst also adopting modern standards created by server vendors as defined in [ircdocs](https://modern.ircdocs.horse/). 

Right now, it's in an experimental state. It can connect to a server without TLS, negotiate capabilities and send/receive over 80 IRC messages and Numerics.

libferretirc exposes a subscription based API which developers can use to manipulate and access a sealed hierarchy of IRC messages in a race-free and atomic manner that preserves message ordering.

Now, how does Gitea handle markdown tables for the support section? idk. :p

| FerretIRC | Client |
|:----------|--------|
|           |        |

## Dependencies

- Java JRE/JDK 17 or newer

## Testing

### Dependencies

Either:

- Docker/Podman
- See: https://java.testcontainers.org/supported_docker_environment/



### Running Tests

Use the gradle wrapper to start the test task, e.g.:

`./gradlew test`

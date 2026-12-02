# Third-party components

## MySQL Connector/J 9.4.0

- Dependency: `com.mysql:mysql-connector-j:9.4.0`. Resolve through Maven, or download the official JAR to `lib/` for the launch scripts.
- Publisher: Oracle / MySQL.
- Source: https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/9.4.0/mysql-connector-j-9.4.0.jar
- Documentation: https://dev.mysql.com/doc/connector-j/en/
- Release notes: https://dev.mysql.com/doc/relnotes/connector-j/en/news-9-4-0.html
- SHA-256: `49ed93c8b2bea9cb0929b85a8a28837b191d0f8eac6919fdcef16e36e2cd53b3`.
- Download integrity was checked against the repository-published SHA-1 file; SHA-256 is recorded above for subsequent local checks.
- Driver license and notices are available inside the official JAR and under `lib/licenses/`.

The build and application use the standard Java/JDBC APIs. X DevAPI is not used; protobuf is excluded from the optional Maven dependency.

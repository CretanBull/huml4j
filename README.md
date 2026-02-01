# huml4j

A Java implementation of the **HUML** (Human-oriented Markup Language) parser and writer. This library provides complete
support for parsing and serializing HUML documents, a human-friendly data format that combines the simplicity of YAML
with the expressiveness of JSON.

## Features

- **HUML Parser**: Deserialize HUML documents into Java objects (Maps, Lists, Strings, Numbers, Booleans, etc.)
- **HUML Writer**: Serialize Java objects back into HUML format
- **Full HUML Compliance**: Support for all HUML v0.2.0 features including:
    - Scalar values (strings, numbers, booleans, null)
    - Multiline dictionaries and lists
    - Inline collections
    - Various number formats (decimal, hexadecimal, octal, binary)
    - Unicode and escaped string support
    - Comments and indentation-based structure
- **Error Handling**: Comprehensive exception reporting with line numbers for debugging
- **Version Support**: Built-in version checking for HUML documents

## Installation

This project uses Maven. Add the following to your `pom.xml`:

```xml

<dependency>
    <groupId>io.github.cretanbull</groupId>
    <artifactId>huml4j</artifactId>
    <version>1.0.0</version>
</dependency>
```

Or build the project locally:

```bash
mvn clean install
```

## Requirements

- **Java**: 25+
- **Maven**: 3.6+
- **Jackson Databind**: 3.0.4+ (for JSON serialization/deserialization)

## Usage

### Parsing HUML

```java
import io.github.cretanbull.huml4j.api.HumlParser;

String humlData = """
        user:
          name: "John Doe"
          age: 30
          roles:: admin, user, moderator
        """;

HumlParser parser = new HumlParser(humlData);
Object result = parser.parse();
```

### Writing HUML

```java
import io.github.cretanbull.huml4j.api.HumlWriter;
import io.github.cretanbull.huml4j.config.StringifyConfig;

Map<String, Object> data = new HashMap<>();
data.put("name","John Doe");
data.put("age",30);

HumlWriter writer = new HumlWriter();
StringifyConfig config = new StringifyConfig(true); // Include version header
String humlOutput = writer.stringify(data, config);
```

## Project Structure

```
huml4j/
├── src/main/java/
│   ├── io/github/cretanbull/huml4j/
│   │   ├── api/                 # Public API
│   │   │   ├── HumlParser.java
│   │   │   └── HumlWriter.java
│   │   ├── config/              # Configuration classes
│   │   │   └── StringifyConfig.java
│   │   └── internal/            # Internal implementation
│   │       ├── constants/
│   │       ├── enums/
│   │       ├── exceptions/
│   │       └── utils/
│   └── module-info.java         # Java module definition
├── src/test/java/
│   └── io/github/cretanbull/huml4j/api/
│       ├── HumlParserTest.java
│       └── HumlWriterTest.java
├── src/test/resources/
│   └── huml-tests/              # Test data and assertions
├── pom.xml
└── LICENSE
```

## Documentation

### Core Components

#### HumlParser

Main entry point for parsing HUML documents. Handles:

- Version validation
- Indentation-based structure parsing
- Type detection and conversion
- Error reporting with line numbers

#### HumlWriter

Main entry point for serializing Java objects to HUML format. Supports:

- Configuration options (e.g., version header inclusion)
- Nested structure formatting
- Proper indentation

#### Configuration

- **StringifyConfig**: Configuration class for customizing HUML serialization

#### Internal Modules

- **constants/**: Character, numeric, operator, regex, and version constants
- **enums/**: Data type enumeration for type detection
- **exceptions/**: Custom exceptions (`HumlParserException`, `HumlWriterException`, `UnsupportedVersionException`)
- **utils/**: Utility functions for string manipulation

### HUML Format Overview

HUML is a human-readable markup language designed to be both readable and expressive:

```huml
%HUML v0.2.0

# Single-line comment
user_info::
  # Scalar values
  name: "Alice"
  age: 28
  email: "alice@example.com"
  verified: true
  
  # Lists
  tags:: important, active, verified
  
  # Nested structures
  address::
    street: "123 Main St"
    city: "Springfield"
    zip: 12345
```

## Testing

The project includes comprehensive test suites using JUnit 5:

```bash
mvn test
```

Test fixtures include:

- Sample HUML documents in `src/test/resources/huml-tests/documents/`
- Corresponding JSON assertions for validation
- Parser error cases and edge scenarios

## Development

### Building from Source

```bash
mvn clean compile
```

### Running Tests

```bash
mvn test
```

### Creating a JAR

```bash
mvn package
```

## Contributing

Contributions are welcome! Please ensure:

- Code follows the existing style and conventions
- All tests pass before submitting
- New features include appropriate test coverage
- Error messages are clear and helpful

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Related Resources

- [HUML Language Specification](https://huml.io/specifications/v0-2-0/)
- [HUML Test Data](https://github.com/huml-lang/tests)

## Author

Salvino D'sa

## Version

1.0.0 (Based on HUML v0.2.0)

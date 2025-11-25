package scheduler.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class JsonUtils {

    public static Object parse(String json) {
        return new SimpleJsonParser(json).parseValue();
    }

    public static String serialize(Object object) {
        StringBuilder sb = new StringBuilder();
        serializeValue(object, sb);
        return sb.toString();
    }

    private static void serializeValue(Object value, StringBuilder sb) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String) {
            sb.append('"');
            escapeString((String) value, sb);
            sb.append('"');
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value.toString());
        } else if (value instanceof List) {
            sb.append('[');
            List<?> list = (List<?>) value;
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(',');
                serializeValue(list.get(i), sb);
            }
            sb.append(']');
        } else if (value instanceof Map) {
            sb.append('{');
            Map<?, ?> map = (Map<?, ?>) value;
            int i = 0;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (i > 0) sb.append(',');
                sb.append('"');
                escapeString(String.valueOf(entry.getKey()), sb);
                sb.append("\":");
                serializeValue(entry.getValue(), sb);
                i++;
            }
            sb.append('}');
        } else {
            throw new IllegalArgumentException("Unsupported type for JSON serialization: " + value.getClass().getName());
        }
    }

    private static void escapeString(String s, StringBuilder sb) {
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < ' ') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
    }

    private static final class SimpleJsonParser {

        private final String json;
        private int index;

        private SimpleJsonParser(String json) {
            this.json = json;
            this.index = 0;
        }

        private Object parseValue() {
            skipWhitespace();
            if (index >= json.length()) {
                throw new IllegalStateException("Unexpected end of JSON input");
            }
            char c = json.charAt(index);
            switch (c) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                    return parseLiteral("true", Boolean.TRUE);
                case 'f':
                    return parseLiteral("false", Boolean.FALSE);
                case 'n':
                    return parseLiteral("null", null);
                default:
                    if (c == '-' || Character.isDigit(c)) {
                        return parseNumber();
                    }
                    throw new IllegalStateException(
                        "Unexpected character '" + c + "' at position " + index
                    );
            }
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                expect('}');
                return map;
            }
            while (true) {
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                if (peek('}')) {
                    expect('}');
                    break;
                }
                expect(',');
            }
            return map;
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                expect(']');
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(']')) {
					expect(']');
					break;
				}
				expect(',');
			}
			return list;
		}

		private String parseString() {
			expect('"');
			StringBuilder sb = new StringBuilder();
			while (index < json.length()) {
				char c = json.charAt(index++);
				if (c == '"') {
					break;
				}
				if (c == '\\') {
					if (index >= json.length()) {
						throw new IllegalStateException(
							"Invalid escape sequence in JSON string"
						);
					}
					char esc = json.charAt(index++);
					switch (esc) {
						case '"':
						case '\\':
						case '/':
							sb.append(esc);
							break;
						case 'b':
							sb.append('\b');
							break;
						case 'f':
							sb.append('\f');
							break;
						case 'n':
							sb.append('\n');
							break;
						case 'r':
							sb.append('\r');
							break;
						case 't':
							sb.append('\t');
							break;
						case 'u':
							sb.append(parseUnicode());
							break;
						default:
							throw new IllegalStateException(
								"Unsupported escape character: \\" + esc
							);
					}
				} else {
					sb.append(c);
				}
			}
			return sb.toString();
		}

		private char parseUnicode() {
			if (index + 4 > json.length()) {
				throw new IllegalStateException(
					"Invalid unicode escape in JSON string"
				);
			}
			int codePoint = Integer.parseInt(
				json.substring(index, index + 4),
				16
			);
			index += 4;
			return (char) codePoint;
		}

		private Number parseNumber() {
			int start = index;
			if (json.charAt(index) == '-') {
				index++;
			}
			while (
				index < json.length() && Character.isDigit(json.charAt(index))
			) {
				index++;
			}
			boolean isFractional = false;
			if (index < json.length() && json.charAt(index) == '.') {
				isFractional = true;
				index++;
				while (
					index < json.length() &&
					Character.isDigit(json.charAt(index))
				) {
					index++;
				}
			}
			if (index < json.length()) {
				char c = json.charAt(index);
				if (c == 'e' || c == 'E') {
					isFractional = true;
					index++;
					if (index < json.length()) {
						char sign = json.charAt(index);
						if (sign == '+' || sign == '-') {
							index++;
						}
					}
					while (
						index < json.length() &&
						Character.isDigit(json.charAt(index))
					) {
						index++;
					}
				}
			}
			String number = json.substring(start, index);
			return isFractional
				? Double.parseDouble(number)
				: Long.parseLong(number);
		}

		private Object parseLiteral(String literal, Object value) {
			if (json.startsWith(literal, index)) {
				index += literal.length();
				return value;
			}
			throw new IllegalStateException(
				"Expected literal '" + literal + "'"
			);
		}

		private void skipWhitespace() {
			while (index < json.length()) {
				char c = json.charAt(index);
				if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
					index++;
				} else {
					break;
				}
			}
		}

		private boolean peek(char expected) {
			skipWhitespace();
			return index < json.length() && json.charAt(index) == expected;
		}

		private void expect(char expected) {
			skipWhitespace();
			if (index >= json.length() || json.charAt(index) != expected) {
				throw new IllegalStateException(
					"Expected '" + expected + "' at position " + index
				);
			}
			index++;
		}
	}
}

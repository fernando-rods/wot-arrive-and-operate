/* ============================================================ */
// Artifact: WoT gateway
// Agent <-> Artifact <-> Node-RED <-> MQTT Broker <-> Thing
/* ============================================================ */

package net;
import cartago.*;
import jason.asSyntax.*;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonArray;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.LinkedHashSet;

public class WoTArt extends jacamo.rest.util.DummyArt {

    private String actionEndpoint;
    private String discoveryEndpoint;
    private final Map<String, ObsProperty> observedProperties = new HashMap<>();

    public void init(String endpoint, String discoveryEndpoint) {
        this.actionEndpoint = endpoint;
        this.discoveryEndpoint = discoveryEndpoint;
        super.register(endpoint);
    }

    // Discovery Thing Descriptions: descobre todas as TDs disponíveis
    @OPERATION
    public void discoverTDs(OpFeedbackParam<String> result) {
        try {
            String json = request("GET", discoveryEndpoint, null, 200);
            // JSON catalog validation is performed by interpretTDs().
            result.set(json);
        } catch (Exception e) {
            failed("Discovery failed: " + e.getMessage());
        }
    }

    // GET TD: obtém uma TD específica
    @OPERATION
    public void getTD(String thing, OpFeedbackParam<String> result) {
        try {
            if (!validName(thing)) {
                throw new Exception("Invalid Thing identifier");
            }
            String json = request("GET", discoveryEndpoint + "/" + thing, null, 200);
            new JsonParser().parse(json).getAsJsonObject();
            result.set(json);
        } catch (Exception e) {
	        failed("TD retrieval failed: " + e.getMessage());
        }
    }

    // Basic HTTP client; the TD gateway uses the Docker service name.
    private String request(String method, String endpoint, String body, int expected) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(5000);
            c.setReadTimeout(10000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept", "application/td+json, application/json");
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = c.getResponseCode();
            InputStream stream = status >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = "";
            if (stream != null) {
                try (InputStream in = stream; ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[4096];
                    int n;
                    while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
                    text = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
                }
            }
            if (status != expected) throw new Exception("HTTP " + status + ": " + text);
            return text;
        } finally {
            c.disconnect();
        }
    }

    // This experiment uses local names which are valid Jason atoms.
    private boolean validName(String name) {
        return name != null && name.matches("[a-z][A-Za-z0-9_]*");
    }

    private boolean hasOp(JsonObject form, String op) {
        JsonElement value = form.get("op");
        if (value == null || value.isJsonNull()) return false;
        if (value.isJsonArray()) {
            for (JsonElement item : value.getAsJsonArray()) {
                if (isString(item) && op.equals(item.getAsString())) return true;
            }
            return false;
        }
        return isString(value) && op.equals(value.getAsString());
    }

    private String text(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        return isString(value) ? value.getAsString() : "";
    }

    private boolean isString(JsonElement value) {
        return value != null && value.isJsonPrimitive() &&
               value.getAsJsonPrimitive().isString();
    }

    private boolean isFiniteNumber(JsonElement value) {
        return value != null && value.isJsonPrimitive() &&
               value.getAsJsonPrimitive().isNumber() &&
               Double.isFinite(value.getAsDouble());
    }

    private boolean hasOnlyKeys(JsonObject obj, String... allowed) {
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            boolean found = false;
            for (String key : allowed) {
                if (key.equals(entry.getKey())) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    // MQTT binding supported by the current Node-RED gateway.
    private boolean validMqttTopic(String topic) {
        return topic != null && !topic.isEmpty() &&
               topic.indexOf('+') < 0 && topic.indexOf('#') < 0 &&
               topic.indexOf(0) < 0;
    }

    private boolean supportedQos(JsonElement qos) {
        if (isString(qos)) {
            String v = qos.getAsString();
            return "0".equals(v) || "1".equals(v) || "2".equals(v);
        }
        if (!isFiniteNumber(qos)) return false;
        double v = qos.getAsDouble();
        return v == 0 || v == 1 || v == 2;
    }

    // The gateway subscribes to wot/+/properties/+ and wot/+/events/+.
    private boolean receivedByGateway(String topic) {
        if (!validMqttTopic(topic)) return false;
        String[] levels = topic.split("/", -1);
        return levels.length == 4 && "wot".equals(levels[0]) &&
               ("properties".equals(levels[2]) || "events".equals(levels[2]));
    }

    // The resolver counts matching affordances, not individual Forms.
    // Count even incompatible descriptions: Node-RED rejects ambiguity first.
    private boolean uniqueObservationTopic(JsonArray catalog, String topic) {
        int matches = 0;
        for (JsonElement item : catalog) {
            if (!item.isJsonObject()) continue;
            JsonObject td = item.getAsJsonObject();
            for (String category : new String[]{"properties", "events"}) {
                JsonElement group = td.get(category);
                if (group == null || !group.isJsonObject()) continue;
                for (Map.Entry<String, JsonElement> entry : group.getAsJsonObject().entrySet()) {
                    if (!entry.getValue().isJsonObject()) continue;
                    JsonElement forms = entry.getValue().getAsJsonObject().get("forms");
                    if (forms == null || !forms.isJsonArray()) continue;
                    for (JsonElement form : forms.getAsJsonArray()) {
                        if (form.isJsonObject() &&
                            topic.equals(text(form.getAsJsonObject(), "mqv:filter"))) {
                            if (++matches > 1) return false;
                            break;
                        }
                    }
                }
            }
        }
        return matches == 1;
    }

    private boolean compatible(JsonObject affordance, String operation,
                               String packet, String topicKey, JsonArray catalog) {
        JsonElement forms = affordance.get("forms");
        if (forms == null || !forms.isJsonArray()) return false;

        for (JsonElement item : forms.getAsJsonArray()) {
            if (!item.isJsonObject()) continue;
            JsonObject form = item.getAsJsonObject();
            if (!hasOp(form, operation) ||
                !"mqtt://mosquitto:1883".equals(text(form, "href")) ||
                !"application/json".equals(text(form, "contentType")) ||
                !packet.equals(text(form, "mqv:controlPacket"))) continue;

            String topic = text(form, topicKey);
            if (!validMqttTopic(topic)) continue;

            if ("publish".equals(packet)) {
                JsonElement retain = form.get("mqv:retain");
                if (supportedQos(form.get("mqv:qos")) && retain != null &&
                    retain.isJsonPrimitive() && retain.getAsJsonPrimitive().isBoolean() &&
                    !retain.getAsBoolean()) return true;
            } else if ("subscribe".equals(packet)) {
                // QoS and retain are not checked by Resolve TD perception;
                // the MQTT In nodes control the subscription.
                if (receivedByGateway(topic) && uniqueObservationTopic(catalog, topic)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void fact(List<String> facts, String name, Term... args) {
        facts.add(ASSyntax.createLiteral(name, args).toString());
    }

    // Expand a compact semantic identifier using the local TD context.
    // Experimental subset of JSON-LD context processing.
    private String expandSemanticType(JsonObject td, String type) {
        if (type == null || type.isEmpty()) {
            return "";
        }

        if (type.startsWith("https://") || type.startsWith("http://") || type.startsWith("urn:")) {
            return type;
        }

        int separator = type.indexOf(':');
        if (separator <= 0) {
            return "";
        }

        String prefix = type.substring(0, separator);
        String localName = type.substring(separator + 1);

        if (localName.isEmpty()) {
            return "";
        }

        JsonElement context = td.get("@context");

        if (context == null) {
            return "";
        }

        List<JsonObject> contexts = new ArrayList<>();

        if (context.isJsonObject()) {
            contexts.add(context.getAsJsonObject());
        } else if (context.isJsonArray()) {
            for (JsonElement entry : context.getAsJsonArray()) {
                if (entry.isJsonObject()) {
                    contexts.add(entry.getAsJsonObject());
                }
            }
        }

        String namespace = "";

        for (JsonObject entry : contexts) {
            JsonElement definition = entry.get(prefix);
            if (definition != null && definition.isJsonPrimitive() && definition.getAsJsonPrimitive().isString()) {
                namespace = definition.getAsString();
            } else if (definition != null && definition.isJsonObject()) {
                namespace = text(definition.getAsJsonObject(), "@id");
            }
        }

        if (!namespace.startsWith("https://") && !namespace.startsWith("http://") && !namespace.startsWith("urn:")) {
            return "";
        }

        return namespace + localName;
    }

    // Generate symbolic facts from semantic affordance annotations.
    private void semanticFacts(List<String> facts, JsonObject td, JsonObject affordance, String predicate, Term thing, Term name) {
        JsonElement annotation = affordance.get("@type");

        if (annotation == null || annotation.isJsonNull()) {
            return;
        }

        List<String> types = new ArrayList<>();
        if (annotation.isJsonPrimitive() && annotation.getAsJsonPrimitive().isString()) {
            types.add(annotation.getAsString());
        } else if (annotation.isJsonArray()) {
            for (JsonElement item : annotation.getAsJsonArray()) {
                if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
                    types.add(item.getAsString());
                }
            }
        }

        for (String type : types) {
            String semanticType = expandSemanticType(td, type);
            if (!semanticType.isEmpty()) {
                fact(facts, predicate, thing, name, ASSyntax.createString(semanticType));
            }
        }
    }

    // Supported DataSchema subset; the gateway validates actual payloads.
    private boolean supportedDataType(String type) {
        return "string".equals(type) || "integer".equals(type) || "number".equals(type);
    }

    // DataSchema subset implemented by Resolve TD perception.
    private boolean supportedDataSchema(JsonObject schema) {
        String type = text(schema, "type");
        if (!supportedDataType(type) || !hasOnlyKeys(schema,
                "title", "titles", "description", "descriptions", "@type", "unit",
                "readOnly", "writeOnly", "observable", "forms", "type", "enum",
                "minimum", "maximum")) return false;

        if ("string".equals(type) && (schema.has("minimum") || schema.has("maximum"))) {
            return false;
        }
        if (schema.has("minimum") && !isFiniteNumber(schema.get("minimum"))) return false;
        if (schema.has("maximum") && !isFiniteNumber(schema.get("maximum"))) return false;
        if (schema.has("enum")) {
            JsonElement values = schema.get("enum");
            if (!values.isJsonArray() || values.getAsJsonArray().size() == 0) return false;
        }
        // Conservative additional check: inverted bounds admit no value.
        if (schema.has("minimum") && schema.has("maximum") &&
            schema.get("minimum").getAsDouble() > schema.get("maximum").getAsDouble()) {
            return false;
        }
        return true;
    }

    // Same Input DataSchema subset as Extract action command.
    private boolean supportedActionInput(JsonObject schema) {
        if (!"string".equals(text(schema, "type")) ||
            !hasOnlyKeys(schema, "type", "enum", "title", "description", "@type")) {
            return false;
        }
        if (!schema.has("enum")) return true;
        JsonElement values = schema.get("enum");
        if (!values.isJsonArray() || values.getAsJsonArray().size() == 0) return false;
        for (JsonElement v : values.getAsJsonArray()) {
            if (!isString(v)) return false;
        }
        return true;
    }

    // Only emit enum facts for values that can actually match this schema.
    private boolean matchesDataTypeAndBounds(JsonObject schema, JsonElement value) {
        String type = text(schema, "type");
        if ("string".equals(type)) return isString(value);
        if (!isFiniteNumber(value)) return false;
        double v = value.getAsDouble();
        if ("integer".equals(type) && v != Math.rint(v)) return false;
        return (!schema.has("minimum") || v >= schema.get("minimum").getAsDouble()) &&
               (!schema.has("maximum") || v <= schema.get("maximum").getAsDouble());
    }

    private void dataFacts(List<String> facts, String prefix, JsonObject schema,
                           Term thing, Term name) {
        String type = text(schema, "type");
        fact(facts, prefix + "_data_type", thing, name, ASSyntax.createAtom(type));

        String unit = text(schema, "unit");
        if (!unit.isEmpty()) {
            fact(facts, prefix + "_unit", thing, name, ASSyntax.createString(unit));
        }
        for (String bound : new String[]{"minimum", "maximum"}) {
            JsonElement value = schema.get(bound);
            if (isFiniteNumber(value)) {
                fact(facts, prefix + "_" + bound, thing, name, jsonValueToTerm(value));
            }
        }
        JsonElement values = schema.get("enum");
        if (values != null && values.isJsonArray()) {
            fact(facts, prefix + "_has_enum", thing, name);
            for (JsonElement value : values.getAsJsonArray()) {
                if (matchesDataTypeAndBounds(schema, value)) {
                    fact(facts, prefix + "_enum_value", thing, name, jsonValueToTerm(value));
                }
            }
        }
    }

    // Interpret Thing Descriptions into symbolic interface facts and semantic affordance annotations.
    @OPERATION
    public void interpretTDs(String json, OpFeedbackParam<String> result) {
        try {
            JsonArray catalog = new JsonParser().parse(json).getAsJsonArray();
            List<String> facts = new ArrayList<>();
            LinkedHashSet<String> titles = new LinkedHashSet<>();
            LinkedHashSet<String> ids = new LinkedHashSet<>();

            // Validate identities before interpreting any affordances.
            for (JsonElement item : catalog) {
                if (!item.isJsonObject()) {
                    throw new IllegalArgumentException("Catalog entry is not an object");
                }
                JsonObject td = item.getAsJsonObject();
                String title = text(td, "title");
                String id = text(td, "id");
                if (!validName(title) || id.trim().isEmpty() || !id.equals(id.trim())) {
                    throw new IllegalArgumentException("Invalid TD identity: " + title);
                }
                if (!titles.add(title) || !ids.add(id)) {
                    throw new IllegalArgumentException("Duplicate Thing identity: " + title);
                }
            }

            for (JsonElement item : catalog) {
                JsonObject td = item.getAsJsonObject();
                Term thing = ASSyntax.createAtom(text(td, "title"));
                fact(facts, "td_thing", thing, ASSyntax.createString(text(td, "id")));

                for (String category : new String[]{"properties", "actions", "events"}) {
                    if (!td.has(category) || !td.get(category).isJsonObject()) continue;
                    for (Map.Entry<String, JsonElement> entry : td.getAsJsonObject(category).entrySet()) {
                        if (!validName(entry.getKey()) || !entry.getValue().isJsonObject()) continue;
                        JsonObject a = entry.getValue().getAsJsonObject();
                        Term name = ASSyntax.createAtom(entry.getKey());

                        if ("properties".equals(category)) {
                            if (!compatible(a, "observeproperty", "subscribe", "mqv:filter", catalog) ||
                                !supportedDataSchema(a)) continue;
                            fact(facts, "td_property", thing, name);
                            dataFacts(facts, "td_property", a, thing, name);
                            semanticFacts(facts, td, a, "td_property_semantic_type", thing, name);

                        } else if ("events".equals(category)) {
                            JsonElement data = a.get("data");
                            if (data == null || !data.isJsonObject() ||
                                !compatible(a, "subscribeevent", "subscribe", "mqv:filter", catalog)) continue;
                            JsonObject schema = data.getAsJsonObject();
                            if (!supportedDataSchema(schema)) continue;
                            fact(facts, "td_event", thing, name);
                            dataFacts(facts, "td_event", schema, thing, name);
                            semanticFacts(facts, td, a, "td_event_semantic_type", thing, name);

                        } else if ("actions".equals(category)) {
                            JsonElement input = a.get("input");
                            if (input == null || !input.isJsonObject() ||
                                !compatible(a, "invokeaction", "publish", "mqv:topic", catalog)) continue;
                            JsonObject schema = input.getAsJsonObject();
                            if (!supportedActionInput(schema)) continue;
                            fact(facts, "td_action", thing, name);
                            fact(facts, "td_action_input_type", thing, name, ASSyntax.createAtom("string"));
                            // No enum means no explicitly enumerated input values.
                            // Bob's V1 candidate rule still requires td_action_input_value.
                            if (schema.has("enum")) {
                                for (JsonElement v : schema.getAsJsonArray("enum")) {
                                    fact(facts, "td_action_input_value", thing, name, jsonValueToTerm(v));
                                }
                            }
                            semanticFacts(facts, td, a, "td_action_semantic_type", thing, name);
                        }
                    }
                }
            }
            result.set("[" + String.join(",", new LinkedHashSet<>(facts)) + "]");
        } catch (Exception e) {
            failed("TD interpretation failed: " + e.getMessage());
        }
    }

    // Communication: receives a high-level goal for experimental tests.
    @OPERATION
    public void communication(String json) {
        try {
            JsonObject obj = new JsonParser().parse(json).getAsJsonObject();
            JsonElement goal = obj.get("goal");
            if (obj.entrySet().size() != 1 || goal == null ||
                !goal.isJsonPrimitive() || !goal.getAsJsonPrimitive().isString() ||
                !validName(goal.getAsString())) {
                throw new IllegalArgumentException("Expected {goal: <valid identifier>}");
            }
            signal("goal_request", stringToAtom(goal.getAsString()));
        } catch (Exception e) {
            failed("[WoTArt] Error operation communication: " + e.getMessage());
        }
    }

    // Reporting: updates the observable state of a Thing property.
    @OPERATION
    public void reporting(String json) {
        try {
            JsonObject obj = new JsonParser().parse(json).getAsJsonObject();
            String thing = obj.get("thing").getAsString();
            String property = obj.get("property").getAsString();
            JsonElement value = obj.get("value");

            Term thingTerm = stringToAtom(thing);
            Term propertyTerm = stringToAtom(property);
            Term valueTerm = jsonValueToTerm(value);
            String key = thing + "/" + property;
            ObsProperty observed = observedProperties.get(key);

            if (observed == null) {
                // Create the observable property.
                observed = defineObsProperty("property_state", thingTerm, propertyTerm, valueTerm);
                observedProperties.put(key, observed);
            } else {
                // Update only the corresponding property value.
                observed.updateValue(2, valueTerm);
            }
        } catch (Exception e) {
            e.printStackTrace();
            failed("[WoTArt] Error operation reporting: " + e.getMessage());
        }
    }

    @OPERATION
    public void invokeTD(String thing, String action, String input, OpFeedbackParam<String> receipt) {
        try {
            if (!validName(thing) || !validName(action) || input == null) {
                throw new IllegalArgumentException("Invalid action request");
            }
            JsonObject command = new JsonObject();
            command.addProperty("functor", "action");
            JsonArray terms = new JsonArray();
            for (String value : new String[]{thing, action, input}) {
                JsonObject term = new JsonObject();
                term.addProperty("value", value);
                terms.add(term);
            }
            command.add("terms", terms);

            String response = request("POST", actionEndpoint, command.toString(), 202);
            JsonElement parsed = new JsonParser().parse(response);
            if (!parsed.isJsonObject()) {
                throw new IllegalArgumentException("Invalid action receipt: expected object");
            }
            JsonObject result = parsed.getAsJsonObject();
            if (text(result, "action_id").trim().isEmpty()) {
                throw new IllegalArgumentException("Invalid action receipt: missing action_id");
            }
            if (!"accepted".equals(text(result, "status")) ||
                !thing.equals(text(result, "thing")) ||
                !action.equals(text(result, "action")) ||
                !"td".equals(text(result, "source"))) {
                throw new IllegalArgumentException("Invalid action receipt: unexpected status, identity or source");
            }
            // HTTP acceptance is not proof of delivery or physical execution.
            receipt.set(response);
        } catch (Exception e) {
            String reason = "Action request failed: " + e.getMessage();
            System.err.println("[WoTArt] " + reason);
            failed(reason);
        }
    }

    // Monitoring: receives an Event notification generated by a Thing.
    @OPERATION
    public void monitoring(String json) { // event(Thing, Event, Data)
        try {
            JsonObject obj = new JsonParser().parse(json).getAsJsonObject();
            String thing = obj.get("thing").getAsString();
            String event = obj.get("event").getAsString();
            JsonElement data = obj.get("data");
            signal("event_occurrence", stringToAtom(thing), stringToAtom(event), jsonValueToTerm(data));
        } catch (Exception e) {
            e.printStackTrace();
            failed("[WoTArt] Error operation monitoring: " + e.getMessage());
        }
    }

     // Convert JSON values uniformly for TD facts and live perceptions.
    private Term jsonValueToTerm(JsonElement value) {
        if (value == null || value.isJsonNull()) {
            return ASSyntax.createAtom("null");
        }
        if (value.isJsonPrimitive()) {
            if (value.getAsJsonPrimitive().isBoolean()) {
                return ASSyntax.createAtom(value.getAsBoolean() ? "true" : "false");
            }
            if (value.getAsJsonPrimitive().isNumber()) {
                if (!isFiniteNumber(value)) {
                    throw new IllegalArgumentException("Non-finite JSON number");
                }
                return ASSyntax.createNumber(value.getAsDouble());
            }
            String v = value.getAsString();
            return validName(v) ? ASSyntax.createAtom(v) : ASSyntax.createString(v);
        }
        // Structured values are outside the current DataSchema subset.
        return ASSyntax.createString(value.toString());
    }

    private Term stringToAtom(String value) {
            return ASSyntax.createAtom(value);
    }
}

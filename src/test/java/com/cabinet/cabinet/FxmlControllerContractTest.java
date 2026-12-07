package com.cabinet.cabinet;

import javafx.fxml.FXML;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FxmlControllerContractTest {
    private static final String FXML_NAMESPACE = "http://javafx.com/fxml";
    private static final Path FXML_DIRECTORY =
            Path.of("src/main/resources/com/cabinet/cabinet");

    @Test
    void allFxmlControllerFieldsAndHandlersExist() throws Exception {
        List<String> problems = new ArrayList<>();
        try (var files = Files.list(FXML_DIRECTORY)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".fxml")).toList()) {
                var factory = DocumentBuilderFactory.newInstance();
                factory.setNamespaceAware(true);
                factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                factory.setFeature(
                        "http://apache.org/xml/features/disallow-doctype-decl", true);
                var document = factory.newDocumentBuilder().parse(file.toFile());
                Element root = document.getDocumentElement();
                String controllerName = root.getAttributeNS(FXML_NAMESPACE, "controller");
                if (controllerName.isBlank()) continue;
                Class<?> controller = Class.forName(controllerName);
                NodeList elements = document.getElementsByTagName("*");
                for (int i = 0; i < elements.getLength(); i++) {
                    Node node = elements.item(i);
                    if (!(node instanceof Element element)) continue;
                    String id = element.getAttributeNS(FXML_NAMESPACE, "id");
                    if (!id.isBlank() && !hasField(controller, id)) {
                        problems.add(file.getFileName() + ": missing @FXML field " + id);
                    }
                    for (int a = 0; a < element.getAttributes().getLength(); a++) {
                        Node attribute = element.getAttributes().item(a);
                        if (!attribute.getNodeName().startsWith("on")
                                || !attribute.getNodeValue().startsWith("#")) continue;
                        String handler = attribute.getNodeValue().substring(1);
                        if (!hasHandler(controller, handler)) {
                            problems.add(file.getFileName() + ": missing handler " + handler);
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    private boolean hasField(Class<?> controller, String name) {
        for (Class<?> type = controller; type != null; type = type.getSuperclass()) {
            try {
                var field = type.getDeclaredField(name);
                return field.isAnnotationPresent(FXML.class)
                        || java.lang.reflect.Modifier.isPublic(field.getModifiers());
            } catch (NoSuchFieldException ignored) {
                // Continue through the controller's superclass hierarchy.
            }
        }
        return false;
    }

    private boolean hasHandler(Class<?> controller, String name) {
        for (Class<?> type = controller; type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.getName().equals(name)
                        && (method.isAnnotationPresent(FXML.class)
                        || java.lang.reflect.Modifier.isPublic(method.getModifiers()))) {
                    return true;
                }
            }
        }
        return false;
    }
}

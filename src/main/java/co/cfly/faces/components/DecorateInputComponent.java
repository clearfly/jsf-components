package co.cfly.faces.components;

import java.io.IOException;
import java.util.Iterator;
import java.util.Objects;

import co.cfly.faces.utils.RendererTools;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.component.EditableValueHolder;
import jakarta.faces.component.FacesComponent;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIMessages;
import jakarta.faces.component.UISelectBoolean;
import jakarta.faces.component.UISelectMany;
import jakarta.faces.component.UISelectOne;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.component.html.HtmlSelectManyListbox;
import jakarta.faces.component.html.HtmlSelectOneMenu;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.ResponseWriter;

@FacesComponent(value = "co.cfly.faces.components.DecorateInputComponent", namespace = Families.NAMESPACE)
public class DecorateInputComponent extends ComponentBase {

    @Override
    public String getFamily() {
        return Families.OUTPUT_COMPONENT_FAMILY;
    }

    @Override
    public boolean getRendersChildren() {
        return true;
    }

    private static final String STYLE_CLASS_ATTR_NAME = "styleClass";
    private static final String SKIP_CONTROL_CLASS_ATTR_NAME = "skipControlClass";
    private static final String FORM_INPUT_STYLE = "form-control";
    private static final String FORM_SELECT_STYLE = "form-select";
    private static final String HAS_ERROR_STYLE = "has-error";

    @Override
    public void encodeBegin(FacesContext context) throws IOException {
        ResponseWriter writer = context.getResponseWriter();

        final String label = (String) getAttributes().get("label");
        final UIComponent valueComponent = findValueComponent(label);
        final boolean group = isSelectionGroup(valueComponent);
        final String valueComponentId = valueComponent.getClientId(context);
        final boolean nestedLabel = !group && valueComponent.getId().startsWith(UIViewRoot.UNIQUE_ID_PREFIX);

        // Write Outer Div
        final String style = (String) getAttributes().get("style");
        final String styleClass = (String) getAttributes().get("styleClass");
        final String errorsClass = hasErrors(context, valueComponent) ? HAS_ERROR_STYLE : null;
        final String divComputedStyleClass = RendererTools.spaceSeparateStrings("o-decorate-input form-group", styleClass, errorsClass);

        final String labelClass = (String) getAttributes().get("labelClass");
        final String help = (String) getAttributes().get("help");
        writer.startElement("div", this); // Outer Div
        writeId(context);
        writeAttribute("class", divComputedStyleClass, context);
        writeAttribute("style", style, context);

        final boolean required = isRequired(valueComponent);
        if (group) {
            writer.startElement("fieldset", this);
        }
        if (nestedLabel) {
            writer.startElement("div", this);
            writeAttributeIfExists("valueClass", "class", context);
        }

        // Write Label
        final String labelComputedStyleClass = RendererTools.spaceSeparateStrings("form-label", labelClass);
        writer.startElement(group ? "legend" : "label", this);
        if (!group && !nestedLabel) {
            writeAttribute("for", valueComponentId, context);
        }
        writeAttribute("class", labelComputedStyleClass, context);

        if (Objects.nonNull(help)) {
            writer.startElement("span", this);
            writeAttribute("class", RendererTools.spaceSeparateStrings("popover-source", "label-content", labelClass), context);
            writeAttribute("data-bs-toggle", "popover", context);
            writeAttributeIfExists("helpContainer", "data-bs-container", context);
            writeAttributeIfExists("help", "data-bs-content", context);
            writeAttributeIfExistsOrDefault("helpContainer", "data-bs-container", "body", context);
            writeAttributeIfExistsOrDefault("helpPlacement", "data-bs-placement", "right", context);
            writeAttributeIfExistsOrDefault("helpTrigger", "data-bs-trigger", "hover", context);
            writeAttributeIfExistsOrDefault("helpDelay", "data-bs-delay", "0", context);
            writeAttributeIfExistsOrDefault("helpHtml", "data-bs-html", "true", context);
            writer.write(label);
            writer.endElement("span");
        }
        else {
            writer.startElement("span", this);
            writeAttribute("class", "label-content", context);
            writer.write(label);
            writer.endElement("span");
        }

        if (required) {
            writer.startElement("span", this);
            writer.writeAttribute("class", "required", null);
            writer.write("*");
            writer.endElement("span");
        }

        if (nestedLabel) {
            encodeValue(context);
            writer.endElement("label");
        }
        else {
            writer.endElement(group ? "legend" : "label");
            writer.startElement("div", this);
            writeAttributeIfExists("valueClass", "class", context);
            encodeValue(context);
        }

        // Write Help Block and Messages
        writer.startElement("div", this);
        writeAttribute("class", "invalid-feedback", context);
        UIMessages messages = new UIMessages();
        messages.setParent(valueComponent.getParent());
        messages.setFor(valueComponentId);
        messages.encodeAll(context);
        writer.endElement("div");
        writer.endElement("div");

        if (group) {
            writer.endElement("fieldset");
        }
    }

    @Override
    public void encodeChildren(FacesContext context) {
        // Since Children are rendered manually in the encodeBegin we don't want to render them twice
    }

    @Override
    public void encodeEnd(FacesContext context) throws IOException {
        ResponseWriter writer = context.getResponseWriter();
        writer.endElement("div"); // Outer Div
    }

    private boolean hasErrors(FacesContext facesContext, UIComponent valueComponent) {
        EditableValueHolder valueHolder = (EditableValueHolder) valueComponent;
        if (!valueHolder.isValid()) {
            return true;
        }
        else {
            Iterator<FacesMessage> it = facesContext.getMessages(valueComponent.getClientId());
            while (it.hasNext()) {
                if (it.next().getSeverity().compareTo(FacesMessage.SEVERITY_WARN) >= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private UIComponent findValueComponent(String labelName) {
        int editableValueCount = 0;
        UIComponent editableValueHolder = null;
        for (UIComponent c : getChildren()) {
            if (c instanceof EditableValueHolder) {
                editableValueCount++;
                editableValueHolder = c;
            }
        }

        if (editableValueCount != 1) {
            throw new RuntimeException("Must have One and only One EditableValueHolder child. Has: " + editableValueCount + " Label: " + labelName);
        }

        return editableValueHolder;
    }

    private boolean isRequired(UIComponent valueComponent) {
        if (valueComponent instanceof UISelectBoolean) {
            // Don't show booleans as required. It is confusing
            return false;
        }
        else {
            return ((EditableValueHolder) valueComponent).isRequired();
        }
    }

    private boolean isSelectionGroup(UIComponent component) {
        return (component instanceof UISelectOne || component instanceof UISelectMany)
                && !"jakarta.faces.Menu".equals(component.getRendererType())
                && !"jakarta.faces.Listbox".equals(component.getRendererType());
    }

    private void encodeValue(FacesContext context) throws IOException {
        final boolean skipControlClass = Boolean.parseBoolean((String) getAttributes().getOrDefault(SKIP_CONTROL_CLASS_ATTR_NAME, "false"));
        for (UIComponent c : getChildren()) {
            if (!skipControlClass && c instanceof EditableValueHolder) {
                String styleClass = (String) c.getAttributes().get(STYLE_CLASS_ATTR_NAME);
                if (c instanceof HtmlSelectOneMenu || c instanceof HtmlSelectManyListbox) {
                    styleClass = addStyleClassIfNecessary(styleClass, FORM_SELECT_STYLE);
                }
                else {
                    styleClass = addStyleClassIfNecessary(styleClass, FORM_INPUT_STYLE);
                }
                c.getAttributes().put(STYLE_CLASS_ATTR_NAME, styleClass);
            }
            c.encodeAll(context);
        }
    }

    private String addStyleClassIfNecessary(final String existing, final String targetClass) {
        if (existing == null || existing.isEmpty()) {
            return targetClass;
        }
        else if (!existing.contains(targetClass)) {
            return existing + " " + targetClass;
        }
        else {
            //Already exists so no need to add target
            return existing;
        }
    }
}

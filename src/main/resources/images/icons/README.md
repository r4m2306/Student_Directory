# Custom Icons Setup

## Directory Structure
Place your custom icons in:
```
src/main/resources/images/icons/
├── user-icon.png          (80x80px for perfect circle)
├── calendar-icon.png      (24x24px for header)
├── lightbulb-icon.png     (20x20px for inspiration)
└── brain-icon.png         (20x20px for study tips)
```

## Icon Specifications
- **User Icon**: 80x80px PNG with transparent background
- **Header Icons**: 24x24px PNG 
- **Section Icons**: 20x20px PNG
- **Format**: PNG with transparency preferred
- **Colors**: Can be any color, JavaFX can tint them with CSS

## Code Examples

### Replace Emoji with Custom Image:
```java
// Instead of: Label userIcon = new Label("👤");
ImageView userIcon = new ImageView();
userIcon.setImage(new Image(getClass().getResourceAsStream("/images/icons/user-icon.png")));
userIcon.setFitWidth(40);
userIcon.setFitHeight(40);
userIcon.setStyle("-fx-background-color: #4285f4; -fx-background-radius: 50px; -fx-padding: 20px;");
```

### For Header Icons:
```java
// Replace: Label icon = new Label("📅");
ImageView calendarIcon = new ImageView();
calendarIcon.setImage(new Image(getClass().getResourceAsStream("/images/icons/calendar-icon.png")));
calendarIcon.setFitWidth(24);
calendarIcon.setFitHeight(24);
```


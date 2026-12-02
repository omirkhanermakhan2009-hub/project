package kz.ums.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import kz.ums.AppContext;
import kz.ums.util.I18n;
import kz.ums.view.Async;
import kz.ums.view.ViewManager;

/** Экран входа. Проверку пароля делает AuthService; здесь только ввод и показ ошибки. */
public class LoginController {

    @FXML private TextField loginField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;
    @FXML private ToggleButton ruButton;
    @FXML private ToggleButton kkButton;

    @FXML
    private void initialize() {
        (I18n.isKazakh() ? kkButton : ruButton).setSelected(true);
        loginField.requestFocus();
    }

    @FXML
    private void onLogin() {
        String login = loginField.getText();
        String password = passwordField.getText();
        if (login == null || login.isBlank() || password == null || password.isEmpty()) {
            showError(I18n.get("login.empty"));
            return;
        }
        loginButton.setDisable(true);
        hideError();
        // хэширование пароля занимает время, поэтому в фоне — окно не зависает
        Async.run(() -> AppContext.get().auth.login(login, password),
                user -> ViewManager.show("shell"),
                error -> {
                    loginButton.setDisable(false);
                    passwordField.clear();
                    showError(error.getMessage());
                });
    }

    @FXML
    private void onRussian() {
        switchLanguage("ru");
    }

    @FXML
    private void onKazakh() {
        switchLanguage("kk");
    }

    private void switchLanguage(String tag) {
        I18n.setLanguage(tag);
        ViewManager.reload();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setManaged(true);
        errorLabel.setVisible(true);
    }

    private void hideError() {
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
    }
}

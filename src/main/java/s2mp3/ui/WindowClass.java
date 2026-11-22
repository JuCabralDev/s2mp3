package s2mp3.ui;

import java.awt.Toolkit;
import java.lang.reflect.Field;

/**
 * Dá à janela a classe {@code s2mp3} no X11 (o Hyprland mostra como "class"). Sem isso o Java
 * usa o nome da classe principal, e o lançador não associa a janela ao atalho
 * ({@code StartupWMClass} no {@code .desktop}).
 *
 * <p>Não há API pública para isso; o jeito conhecido é mudar um campo interno do toolkit. O
 * manifesto do JAR libera o acesso ({@code Add-Opens: java.desktop/sun.awt.X11}). Se não der
 * (outro toolkit, rodando pelo Maven), fica a classe padrão — nada quebra.
 */
final class WindowClass {

    private WindowClass() {
    }

    /** Precisa rodar antes da primeira janela: a classe é gravada quando a janela é criada. */
    static void set(String name) {
        try {
            Toolkit toolkit = Toolkit.getDefaultToolkit();
            Field field = toolkit.getClass().getDeclaredField("awtAppClassName");
            field.setAccessible(true);
            field.set(null, name);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Sem acesso ao campo: segue com a classe padrão.
        }
    }
}

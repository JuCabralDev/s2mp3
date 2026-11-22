package s2mp3.usb;

/** Problema na cópia para o pendrive, com mensagem pronta para mostrar. */
public class UsbException extends RuntimeException {

    public UsbException(String message) {
        super(message);
    }

    public UsbException(String message, Throwable cause) {
        super(message, cause);
    }
}

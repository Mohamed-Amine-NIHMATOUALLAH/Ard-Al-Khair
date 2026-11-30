import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

class NativeValidationFixture {
    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "stdout" -> System.out.println("standard-output");
            case "stderr" -> System.err.println("mailpit Pulling");
            case "failure" -> {
                System.err.println("port is already allocated; password=fixture-secret; Bearer fixture.token.secret");
                System.exit(17);
            }
            case "argument" -> System.out.print(args[1]);
            case "directory" -> System.out.print(Path.of("").toAbsolutePath().getFileName());
            case "stdin" -> System.out.print(new String(System.in.readAllBytes(), StandardCharsets.UTF_8));
            default -> throw new IllegalArgumentException("fixture mode");
        }
    }
}

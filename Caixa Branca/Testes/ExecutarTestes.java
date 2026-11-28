package testes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import original.EstoqueArquivo;
import revisado.EstoqueArquivo_Revisado;

/**
 * Executa um conjunto repetível de testes de caixa-branca / caixa-cinza sobre
 * as implementações original e revisada do controlo de estoque por CSV.
 *
 * <p>Utiliza diretórios temporários isolados para cada cenário de modo a não
 * contaminar ficheiros de trabalho nem depender de estado residual entre
 * execuções. A saída no terminal pode ser redirecionada para a pasta
 * {@code evidencias/}.</p>
 */
public class ExecutarTestes {

    private static int totalTestes = 0;
    private static int testesPassaram = 0;
    private static int testesFalharam = 0;

    /**
     * Ponto de entrada da suíte de testes repetível.
     *
     * @param args argumentos de linha de comandos (não utilizados)
     */
    public static void main(String[] args) {
        System.out.println("=== INICIO DA EXECUCAO DE TESTES (CENARIO 2 - ESTOQUE CSV) ===");

        executarCenariosRevisado();
        executarEvidenciasFalhaLegado();

        System.out.println();
        System.out.println("=== RESUMO ===");
        System.out.println("Total: " + totalTestes
                + " | Passaram: " + testesPassaram
                + " | Falharam/Falhas-esperadas-legado: " + testesFalharam);

        if (testesFalharam > 0) {
            System.exit(1);
        }
    }

    /**
     * Executa os cenários principais, limites, erros e exceções na versão
     * {@link EstoqueArquivo_Revisado}.
     */
    private static void executarCenariosRevisado() {
        System.out.println("\n--- Testes na versao REVISADA ---");

        // CT01: Caminho 3 (N1 -> N2 -> N3 -> N4 -> N5 -> N6 -> N9) - produto encontrado.
        verificar("CT01_Revisado_ConsultarProdutoExistente", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct01_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;15\nP02;5\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                int qtd = servico.consultarQuantidade("P01");
                assertIgual(15, qtd, "Quantidade esperada para P01");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT02: Caminho 2 (N1 -> N2 -> N3 -> ... -> N7 -> N9) - código não encontrado.
        verificar("CT02_Revisado_ConsultarProdutoInexistente", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct02_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;15\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                int qtd = servico.consultarQuantidade("INEXISTENTE");
                assertIgual(0, qtd, "Quantidade esperada para código inexistente");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT03: Caminho 1 / erro explícito - arquivo de estoque ausente.
        verificar("CT03_Revisado_ArquivoEstoqueInexistente", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct03_");
            try {
                Path csv = dir.resolve("nao_existe.csv");
                Path mov = dir.resolve("movimentacoes.txt");

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                esperarExcecao(NoSuchFileException.class,
                        () -> servico.consultarQuantidade("P01"),
                        "Deveria lançar NoSuchFileException quando estoque.csv não existe");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT04: Limite - arquivo de estoque vazio (0 bytes) retorna 0 sem erro.
        verificar("CT04_Revisado_ArquivoEstoqueVazioRetornaZero", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct04_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                int qtd = servico.consultarQuantidade("P01");
                assertIgual(0, qtd, "Arquivo CSV vazio deve retornar 0");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT05: Entrada inválida / linha malformada na versão revisada.
        verificar("CT05_Revisado_LinhaMalformadaLancaIllegalState", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct05_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;abc\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                esperarExcecao(IllegalStateException.class,
                        () -> servico.consultarQuantidade("P01"),
                        "Deveria lançar IllegalStateException para quantidade não numérica");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT06: registrarSaida caminho feliz (N1 -> N2 -> N3 -> N4 -> N5) + atualização de saldo e log.
        verificar("CT06_Revisado_RegistrarSaidaSucesso", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct06_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;15\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                boolean ok = servico.registrarSaida("P01", 6);

                assertVerdadeiro(ok, "Saída deveria retornar true");
                assertIgual("P01", servico.getUltimaMovimentacao(), "Última movimentação deve ser P01");
                assertIgual(9, servico.consultarQuantidade("P01"), "Saldo restante deve ser 9");

                List<String> linhasMov = Files.readAllLines(mov, StandardCharsets.UTF_8);
                assertVerdadeiro(!linhasMov.isEmpty(), "Arquivo movimentacoes.txt deve conter registo");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT07: registrarSaida saldo insuficiente (N1 -> N2 -> N7).
        verificar("CT07_Revisado_RegistrarSaidaSaldoInsuficiente", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct07_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;5\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                boolean ok = servico.registrarSaida("P01", 10);

                assertFalso(ok, "Saída deve retornar false quando quantidade > disponível");
                assertIgual("", servico.getUltimaMovimentacao(), "Última movimentação não deve mudar");
                assertIgual(5, servico.consultarQuantidade("P01"), "Saldo deve permanecer 5");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT08: Limite - saída exata igual ao saldo disponível (zerando o estoque).
        verificar("CT08_Revisado_RegistrarSaidaSaldoExatoZeraEstoque", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct08_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;15\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                boolean ok = servico.registrarSaida("P01", 15);

                assertVerdadeiro(ok, "Saída exata igual ao saldo disponível deve retornar true");
                assertIgual("P01", servico.getUltimaMovimentacao(), "Última movimentação deve ser P01");
                assertIgual(0, servico.consultarQuantidade("P01"), "Saldo restante deve ser 0");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT09: Quantidade inválida (<= 0) deve ser rejeitada na versão revisada.
        verificar("CT09_Revisado_QuantidadeZeroOuNegativa", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct09_");
            try {
                Path csv = dir.resolve("estoque.csv");
                Path mov = dir.resolve("movimentacoes.txt");
                Files.writeString(csv, "P01;15\n", StandardCharsets.UTF_8);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, mov);
                esperarExcecao(IllegalArgumentException.class,
                        () -> servico.registrarSaida("P01", 0),
                        "Quantidade zero deve lançar IllegalArgumentException");
            } finally {
                limparDiretorio(dir);
            }
        });

        // CT10: Falha na escrita de movimentacoes.txt lança IOException e restaura saldo do CSV.
        verificar("CT10_Revisado_FalhaEscritaMovimentacaoFazRollback", () -> {
            Path dir = Files.createTempDirectory("teste_rev_ct10_");
            Path movComoDiretorio = dir.resolve("movimentacoes_dir.txt");
            try {
                Path csv = dir.resolve("estoque.csv");
                Files.writeString(csv, "P01;15\n", StandardCharsets.UTF_8);
                // Cria um diretório com o mesmo nome do arquivo de movimentações para forçar IOException na escrita.
                Files.createDirectory(movComoDiretorio);

                EstoqueArquivo_Revisado servico = new EstoqueArquivo_Revisado(csv, movComoDiretorio);
                esperarExcecao(IOException.class,
                        () -> servico.registrarSaida("P01", 5),
                        "Falha ao gravar movimentações deve lançar IOException");

                assertIgual(15, servico.consultarQuantidade("P01"),
                        "Saldo no estoque.csv deve ser restaurado (rollback) após falha ao gravar movimentação");
                assertIgual("", servico.getUltimaMovimentacao(),
                        "Última movimentação não deve ser atualizada em caso de falha");
            } finally {
                limparDiretorio(dir);
            }
        });
    }

    /**
     * Demonstra comportamentos problemáticos da versão {@link EstoqueArquivo}
     * original, conforme permitido pela regra de evidências (3.7).
     */
    private static void executarEvidenciasFalhaLegado() {
        System.out.println("\n--- Evidencias de comportamento/falha na versao ORIGINAL ---");

        // Evidência legado 1: arquivo inexistente é engolido e devolve 0 em vez de acusar falha.
        verificar("LEG01_Original_ArquivoInexistenteRetornaZeroSilenciosamente", () -> {
            Path dir = Files.createTempDirectory("teste_leg_01_");
            String dirAnterior = System.getProperty("user.dir");
            try {
                System.setProperty("user.dir", dir.toAbsolutePath().toString());
                EstoqueArquivo legado = new EstoqueArquivo();
                int qtd = legado.consultarQuantidade("P01");
                assertIgual(0, qtd, "Legado retorna 0 silenciosamente quando estoque.csv falta");
            } finally {
                System.setProperty("user.dir", dirAnterior);
                limparDiretorio(dir);
            }
        });

        // Evidência legado 2: saída com quantidade 0 é aceite indevidamente (0 <= disponivel).
        verificar("LEG02_Original_PermiteSaidaZeroSemValidacao", () -> {
            Path dir = Files.createTempDirectory("teste_leg_02_");
            String dirAnterior = System.getProperty("user.dir");
            try {
                Path csv = dir.resolve("estoque.csv");
                Files.writeString(csv, "P01;10\n", StandardCharsets.UTF_8);
                System.setProperty("user.dir", dir.toAbsolutePath().toString());

                EstoqueArquivo legado = new EstoqueArquivo();
                boolean registrou = legado.registrarSaida("P01", 0);
                assertVerdadeiro(registrou, "Legado aceita saída 0 indevidamente");
            } finally {
                System.setProperty("user.dir", dirAnterior);
                limparDiretorio(dir);
            }
        });
    }

    /**
     * Executa uma verificação nomeada e regista o resultado no console.
     *
     * @param nome identificador legível do caso de teste
     * @param acao bloco de teste a executar
     */
    private static void verificar(String nome, BlocoTeste acao) {
        totalTestes++;
        try {
            acao.executar();
            testesPassaram++;
            System.out.println("[PASSOU] " + nome);
        } catch (Throwable ex) {
            testesFalharam++;
            System.out.println("[FALHOU] " + nome + " -> " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    /**
     * Verifica igualdade entre valor esperado e obtido.
     */
    private static void assertIgual(Object esperado, Object obtido, String mensagem) {
        if (esperado == null ? obtido != null : !esperado.equals(obtido)) {
            throw new AssertionError(mensagem + " [esperado=" + esperado + ", obtido=" + obtido + "]");
        }
    }

    /**
     * Verifica se uma condição booleana é verdadeira.
     */
    private static void assertVerdadeiro(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new AssertionError(mensagem);
        }
    }

    /**
     * Verifica se uma condição booleana é falsa.
     */
    private static void assertFalso(boolean condicao, String mensagem) {
        if (condicao) {
            throw new AssertionError(mensagem);
        }
    }

    /**
     * Verifica se um bloco lança uma exceção do tipo esperado.
     */
    private static <T extends Throwable> void esperarExcecao(
            Class<T> tipoEsperado, BlocoTeste acao, String mensagem) {
        try {
            acao.executar();
        } catch (Throwable ex) {
            if (tipoEsperado.isInstance(ex)) {
                return;
            }
            throw new AssertionError(mensagem + " [exceção inesperada: " + ex.getClass().getName() + "]", ex);
        }
        throw new AssertionError(mensagem + " [nenhuma exceção lançada]");
    }

    /**
     * Remove ficheiros e diretório temporário após cada teste.
     */
    private static void limparDiretorio(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted((a, b) -> b.compareTo(a))
                    .forEach(path -> {
                        try {
                            restaurarPermissaoEscritaSeNecessario(path);
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    /**
     * Garante permissão de escrita antes de apagar um caminho temporário em
     * sistemas compatíveis com POSIX.
     */
    private static void restaurarPermissaoEscritaSeNecessario(Path path) {
        try {
            Set<PosixFilePermission> perms = Files.getPosixFilePermissions(path);
            if (!perms.contains(PosixFilePermission.OWNER_WRITE)) {
                Set<PosixFilePermission> atualizado = EnumSet.copyOf(perms);
                atualizado.add(PosixFilePermission.OWNER_WRITE);
                Files.setPosixFilePermissions(path, atualizado);
            }
        } catch (UnsupportedOperationException | IOException ignored) {
        }
    }

    /**
     * Interface funcional para blocos de teste que podem lançar exceções.
     */
    @FunctionalInterface
    private interface BlocoTeste {
        void executar() throws Throwable;
    }
}
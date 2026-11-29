package revisado;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Gerencia a consulta de estoque e o registro de saídas a partir de arquivos
 * CSV e de log de movimentações, corrigindo falhas de E/S, validação e
 * integridade presentes na versão legada.
 */
public class EstoqueArquivo_Revisado {

    private final Path arquivoEstoque;
    private final Path arquivoMovimentacoes;
    private String ultimaMovimentacao = "";

    /**
     * Construtor padrão da classe.
     *
     * <p>Define os arquivos padrão utilizados pelo sistema: {@code estoque.csv}
     * para armazenar os produtos e {@code movimentacoes.txt} para registrar
     * as saídas.</p>
     */
    public EstoqueArquivo_Revisado() {
        this(Path.of("estoque.csv"), Path.of("movimentacoes.txt"));
    }

    /**
     * Construtor que permite definir caminhos personalizados para os arquivos de
     * estoque e de movimentações, facilitando testes isolados com arquivos
     * temporários.
     *
     * @param arquivoEstoque caminho do arquivo CSV do estoque
     * @param arquivoMovimentacoes caminho do arquivo de movimentações
     */
    public EstoqueArquivo_Revisado(Path arquivoEstoque,
            Path arquivoMovimentacoes) {
        this.arquivoEstoque = Objects.requireNonNull(arquivoEstoque,
                "O caminho do arquivo de estoque não pode ser nulo.");
        this.arquivoMovimentacoes = Objects.requireNonNull(arquivoMovimentacoes,
                "O caminho do arquivo de movimentações não pode ser nulo.");
    }

    /**
     * Consulta a quantidade disponível de um produto no arquivo CSV de estoque.
     *
     * <p>Valida o código informado, verifica a existência do arquivo, lê as
     * linhas em UTF-8 e assegura que não haja produtos duplicados nem linhas
     * malformadas.</p>
     *
     * @param codigo código identificador do produto
     * @return quantidade disponível do produto, ou {@code 0} caso o código não
     *         seja encontrado no arquivo
     * @throws IOException caso ocorra erro na leitura do arquivo ou o arquivo
     *         não exista
     * @throws IllegalArgumentException caso o código seja nulo ou vazio
     * @throws IllegalStateException caso existam linhas inválidas ou produtos
     *         duplicados no CSV
     */
    public synchronized int consultarQuantidade(String codigo)
            throws IOException {

        String codigoNormalizado = validarCodigo(codigo);
        verificarExistenciaArquivoEstoque();

        // Lê todas as linhas explicitamente em UTF-8 para evitar problemas de encoding.
        List<String> linhas = Files.readAllLines(
                arquivoEstoque, StandardCharsets.UTF_8);

        int quantidadeEncontrada = -1;

        for (int i = 0; i < linhas.size(); i++) {
            String linha = linhas.get(i);

            // Ignora linhas em branco para não falhar em quebras extras no CSV.
            if (linha.trim().isEmpty()) {
                continue;
            }

            RegistroEstoque registro = validarLinha(linha, i + 1);

            if (registro.codigo.equals(codigoNormalizado)) {
                if (quantidadeEncontrada != -1) {
                    throw new IllegalStateException(
                            "Produto duplicado: " + codigoNormalizado);
                }

                quantidadeEncontrada = registro.quantidade;
            }
        }

        return quantidadeEncontrada == -1 ? 0 : quantidadeEncontrada;
    }

    /**
     * Registra a saída de uma quantidade de produtos do estoque.
     *
     * <p>Valida o código e a quantidade positiva, verifica o saldo disponível
     * no CSV, atualiza o saldo de forma atômica e grava o histórico em
     * {@code movimentacoes.txt}. Se a gravação do log falhar, tenta reverter
     * o estoque para o estado anterior.</p>
     *
     * @param codigo código identificador do produto
     * @param quantidade quantidade de unidades a retirar (deve ser maior que zero)
     * @return {@code true} se a saída foi registrada com sucesso; {@code false}
     *         se o produto não existir ou o saldo for insuficiente
     * @throws IOException caso ocorra falha de E/S na leitura, atualização do
     *         estoque ou gravação das movimentações
     * @throws IllegalArgumentException caso o código seja inválido ou a
     *         quantidade seja menor ou igual a zero
     * @throws IllegalStateException caso existam dados inválidos ou produtos
     *         duplicados no arquivo de estoque
     */
    public synchronized boolean registrarSaida(
            String codigo, int quantidade) throws IOException {

        String codigoNormalizado = validarCodigo(codigo);

        if (quantidade <= 0) {
            throw new IllegalArgumentException(
                    "A quantidade deve ser maior que zero.");
        }

        verificarExistenciaArquivoEstoque();

        List<String> linhasOriginais = Files.readAllLines(
                arquivoEstoque, StandardCharsets.UTF_8);

        List<String> linhasAtualizadas = new ArrayList<>();
        boolean encontrado = false;
        boolean saldoSuficiente = false;

        for (int i = 0; i < linhasOriginais.size(); i++) {
            String linha = linhasOriginais.get(i);

            if (linha.trim().isEmpty()) {
                continue;
            }

            RegistroEstoque registro = validarLinha(linha, i + 1);

            if (registro.codigo.equals(codigoNormalizado)) {
                if (encontrado) {
                    throw new IllegalStateException(
                            "Produto duplicado: " + codigoNormalizado);
                }

                encontrado = true;

                if (quantidade <= registro.quantidade) {
                    saldoSuficiente = true;
                    int novoSaldo = registro.quantidade - quantidade;

                    linhasAtualizadas.add(
                            registro.codigo + ";" + novoSaldo);
                } else {
                    linhasAtualizadas.add(
                            registro.codigo + ";" + registro.quantidade);
                }
            } else {
                linhasAtualizadas.add(
                        registro.codigo + ";" + registro.quantidade);
            }
        }

        if (!encontrado || !saldoSuficiente) {
            return false;
        }

        // Atualiza o estoque antes de registrar a movimentação.
        atualizarArquivoEstoque(linhasAtualizadas);

        String movimentacao = codigoNormalizado + ";"
                + quantidade + ";" + LocalDateTime.now();

        try {
            Path diretorio = arquivoMovimentacoes.toAbsolutePath().getParent();

            if (diretorio != null) {
                Files.createDirectories(diretorio);
            }

            Files.writeString(
                    arquivoMovimentacoes,
                    movimentacao + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );

        } catch (IOException e) {
            // Rollback: tenta restaurar o CSV original se falhar ao gravar o log.
            try {
                atualizarArquivoEstoque(linhasOriginais);
            } catch (IOException rollbackEx) {
                e.addSuppressed(rollbackEx);
            }

            throw e;
        }

        ultimaMovimentacao = codigoNormalizado;
        return true;
    }

    /**
     * Retorna o código do último produto que teve uma saída registrada com
     * sucesso.
     *
     * @return código do produto da última movimentação registrada, ou string
     *         vazia caso nenhuma saída tenha sido registrada
     */
    public synchronized String getUltimaMovimentacao() {
        return ultimaMovimentacao;
    }

    /**
     * Valida e normaliza o código do produto informado.
     *
     * @param codigo código informado na chamada
     * @return código sem espaços nas extremidades
     * @throws IllegalArgumentException caso o código seja {@code null} ou vazio
     */
    private String validarCodigo(String codigo) {
        if (codigo == null || codigo.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Código do produto inválido.");
        }

        return codigo.trim();
    }

    /**
     * Verifica se o arquivo CSV de estoque existe no sistema de arquivos.
     *
     * @throws NoSuchFileException caso o arquivo de estoque não exista
     */
    private void verificarExistenciaArquivoEstoque()
            throws NoSuchFileException {

        if (!Files.exists(arquivoEstoque)) {
            throw new NoSuchFileException(
                    "Arquivo não encontrado: " + arquivoEstoque);
        }
    }

    /**
     * Valida o formato e os valores de uma linha do CSV ({@code codigo;quantidade}).
     *
     * @param linha conteúdo bruto da linha
     * @param numeroLinha número da linha (base 1) para mensagens de erro
     * @return instância de {@link RegistroEstoque} com os dados validados
     * @throws IllegalStateException caso o formato, o código ou a quantidade
     *         sejam inválidos ou negativos
     */
    private RegistroEstoque validarLinha(
            String linha, int numeroLinha) {

        // Limite -1 preserva colunas vazias no final da linha.
        String[] colunas = linha.split(";", -1);

        if (colunas.length != 2 || colunas[0].trim().isEmpty()) {
            throw new IllegalStateException(
                    "Formato inválido na linha " + numeroLinha);
        }

        int quantidade;

        try {
            quantidade = Integer.parseInt(colunas[1].trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                    "Quantidade inválida na linha " + numeroLinha, e);
        }

        if (quantidade < 0) {
            throw new IllegalStateException(
                    "Quantidade negativa na linha " + numeroLinha);
        }

        return new RegistroEstoque(colunas[0].trim(), quantidade);
    }

    /**
     * Grava as linhas atualizadas em um arquivo temporário e substitui o CSV
     * de estoque, tentando movimentação atômica quando suportada.
     *
     * @param linhas linhas formatadas a serem persistidas no estoque
     * @throws IOException caso ocorra falha de E/S durante a escrita,
     *         substituição ou limpeza do arquivo temporário
     */
    private void atualizarArquivoEstoque(List<String> linhas)
            throws IOException {

        Path absoluto = arquivoEstoque.toAbsolutePath();
        Path diretorio = absoluto.getParent();

        Files.createDirectories(diretorio);

        Path temporario = Files.createTempFile(
                diretorio, "estoque_", ".tmp");

        try {
            Files.write(
                    temporario, linhas, StandardCharsets.UTF_8);

            try {
                // MOVE ATÔMICO EVITA LEITURA PARCIAL OU CORRUPÇÃO EM CASO DE FALHA.
                Files.move(
                        temporario,
                        absoluto,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );

            } catch (AtomicMoveNotSupportedException e) {
                // Fallback para sistemas de arquivos que não suportam ATOMIC_MOVE.
                Files.move(
                        temporario,
                        absoluto,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    /**
     * Representa um registro válido de produto e quantidade lido do CSV.
     */
    private static class RegistroEstoque {
        private final String codigo;
        private final int quantidade;

        /**
         * Cria um registro imutável de estoque.
         *
         * @param codigo código do produto
         * @param quantidade quantidade não negativa disponível
         */
        private RegistroEstoque(String codigo, int quantidade) {
            this.codigo = codigo;
            this.quantidade = quantidade;
        }
    }
}
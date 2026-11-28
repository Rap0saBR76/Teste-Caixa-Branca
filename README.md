# Análise de Caixa Branca — Controle de Estoque por Arquivo CSV

## 1. Introdução

Este repositório apresenta a análise de um código Java legado responsável pelo controle de estoque por meio de arquivos CSV, correspondente ao **Cenário 2 — Estoque por arquivo CSV**.

O objetivo da atividade é inspecionar a qualidade e a segurança do código original, modelar o fluxo de controle dos métodos principais, calcular a complexidade ciclomática, identificar caminhos básicos independentes, elaborar e executar testes e comparar a implementação original com uma versão revisada.

A análise foi realizada sobre a classe `EstoqueArquivo`, preservada na pasta `Original/`. A implementação melhorada está em `Revisado/`, e os testes repetíveis estão em `Testes/`.

## 2. Identificação do cenário e organização

**Cenário:** 2 — Controle de Estoque por Arquivo CSV  
**Linguagem:** Java  
**Formato dos dados:** arquivo CSV com separador `;` e estrutura `codigo;quantidade`  
**Arquivos utilizados:**

- `estoque.csv`: armazena os códigos dos produtos e suas quantidades.
- `movimentacoes.txt`: registra as saídas de produtos.

### Estrutura dos arquivos

A estrutura abaixo representa os materiais deste projeto. Os nomes e a capitalização devem ser mantidos iguais aos existentes no repositório para que os caminhos das imagens e dos comandos funcionem.

```text
Caixa Branca/
├── Original/
│   └── EstoqueArquivo.java
├── Revisado/
│   └── EstoqueArquivo_Revisado.java
├── Testes/
│   └── ExecutarTestes.java
├── Diagramas/
│   ├── Consultar quantidade.png
│   ├── Consultar Quatidade.txt
│   ├── Registrar saída.jpeg
│   └── Registrar Saída.txt
├── Evidências/
│   ├── Excucao dos testes.txt
│   ├── Execucao dos testes.png
│   └── Organizaç╞o do projeto.jpeg
├── Javadoc/
└── Planilha_de_teste_Caixa_Branca.xlsx
```

A pasta `Javadoc/` contém a documentação HTML gerada para as classes do projeto.

## 3. Instruções de execução

### 3.1. Requisitos

- JDK 11 ou superior.
- Terminal ou prompt de comando.
- Os arquivos-fonte das pastas `Original/`, `Revisado/` e `Testes/`.

A implementação revisada utiliza recursos da API Java NIO disponíveis no Java 11 ou superior.

### 3.2. Compilar o projeto

Execute os comandos a partir da pasta `Caixa Branca/`:

```bash
mkdir out
javac -d out Original/EstoqueArquivo.java Revisado/EstoqueArquivo_Revisado.java Testes/ExecutarTestes.java
```

### 3.3. Executar os testes

Após a compilação, execute:

```bash
java -cp out testes.ExecutarTestes
```

O programa cria diretórios e arquivos temporários para isolar os cenários de teste. Ao final, apresenta o resultado de cada caso e um resumo da execução.

**Observação:** os comandos acima consideram a estrutura de pastas apresentada neste README. Se os arquivos forem movidos para outra estrutura no GitHub, os caminhos dos comandos também deverão ser ajustados.

## 4. Etapa 1 — Análise estática do código original

A análise estática foi realizada sobre a implementação original, antes das correções. Os registros detalhados estão na planilha `Planilha_de_teste_Caixa_Branca.xlsx`, na aba `CAIXA BRANCA (ESTÁTICO)`.

Foram avaliados oito itens do modelo fornecido na disciplina. Entre os pontos identificados estão:

| Item analisado | Resultado registrado | Observação técnica |
|---|---|---|
| Documentação do código | Não | A classe e os métodos principais não possuíam documentação Javadoc suficiente. |
| Nomenclatura de arquivos | Sim | `EstoqueArquivo.java` possui nome descritivo; os nomes dos arquivos de dados, entretanto, estão fixos no código. |
| Nomenclatura de variáveis e constantes | Não | Os caminhos `estoque.csv` e `movimentacoes.txt` são literais diretamente nos métodos. |
| Condição de parada do laço | Não | O `while` termina quando `readLine()` retorna `null` e há `break` quando o produto é encontrado. |
| NullPointer identificado | Não | Não foi identificado um caso direto no trecho analisado; ainda assim, faltam validações explícitas de entrada. |
| Variáveis não inicializadas | Não | As variáveis locais e o atributo analisados são inicializados antes do uso. |
| Organização e arquitetura | Não | O acesso aos arquivos está acoplado aos métodos e a saída não atualiza o saldo do CSV. |
| Tratamento de exceções | Não | Os blocos `catch` ignoram `IOException`, e os recursos de leitura e escrita não são fechados explicitamente. |

### 4.1. Principais problemas encontrados

**a) Recursos de arquivo sem fechamento explícito**

O código original instancia `BufferedReader` e `FileWriter`, mas não utiliza `try-with-resources` nem fecha explicitamente esses recursos. Isso pode manter arquivos abertos e provocar problemas de disponibilidade de recursos.

**b) Exceções ignoradas**

Os blocos `catch (IOException e)` estão vazios ou apenas comentados. Assim, uma falha de leitura pode ser interpretada como quantidade zero, e uma falha ao registrar uma movimentação pode não ser comunicada adequadamente.

**c) Validação insuficiente do CSV**

O código acessa diretamente `colunas[0]` e `colunas[1]`, sem validar a quantidade de colunas ou o conteúdo da linha. Também não trata adequadamente uma quantidade que não seja numérica.

**d) Ausência de validação da quantidade de saída**

A condição original `quantidade <= disponivel` permite registrar uma saída igual a zero. Não existe validação para impedir valores nulos ou negativos de código de produto.

**e) Saldo do estoque não atualizado**

O método original `registrarSaida()` registra a movimentação em `movimentacoes.txt`, mas não desconta a quantidade retirada de `estoque.csv`. Isso compromete a consistência do estoque.

**f) Caminhos de arquivos fixos**

Os nomes dos arquivos são definidos diretamente nos métodos, dificultando a configuração e o isolamento dos testes.

A planilha registra os artefatos analisados e as recomendações de correção para esses pontos.

## 5. Etapa 2 — Modelagem do fluxo de controle

Os grafos foram elaborados com PlantUML a partir do **código original**, conforme a regra da atividade. Cada grafo representa um dos dois métodos principais.

Para os cálculos, foram considerados os nós de entrada e saída, além dos nós de processamento, decisões e tratamento excepcional representados nos diagramas.

A fórmula utilizada é:

\[
V(G) = E - N + 2P
\]

Onde:

- `V(G)` = complexidade ciclomática;
- `E` = quantidade de arestas;
- `N` = quantidade de nós;
- `P` = quantidade de componentes conectados.

Em cada grafo existe um único componente conectado, portanto `P = 1`.

### 5.1. Método consultarQuantidade(String codigo)

**Diagrama de fluxo:**

![Grafo do método consultarQuantidade](Caixa%20Branca/Diagramas/Consultar%20quantidade.png)

**Contagem do grafo:**

| Elemento | Quantidade |
|---|---:|
| Nós (N), incluindo entrada e saída | 11 |
| Arestas (E), incluindo entrada e saída | 13 |
| Componentes conectados (P) | 1 |

Cálculo:

\[
V(G) = 13 - 11 + 2(1) = 4
\]

**Complexidade ciclomática: 4.**

A conferência alternativa considera três pontos de desvio no grafo: a abertura do arquivo, a condição do `while` e a condição do `if`. Com a região-base, o resultado é quatro.

**Convenções e exceções modeladas:**

- A aresta de sucesso na abertura do CSV conduz ao laço.
- A ocorrência de `IOException` na abertura/leitura conduz ao `catch`.
- A condição do `while` representa tanto a continuação da leitura quanto o término do arquivo.
- A condição do `if` verifica se o código do produto corresponde ao código procurado.
- Quando o produto é encontrado, o fluxo passa pela leitura da quantidade e pelo `break`, seguindo para o retorno.
- O fluxo excepcional representado é o de `IOException`. A conversão por `Integer.parseInt()` pode lançar `NumberFormatException`, mas essa exceção não é capturada no código original e, por isso, não foi desenhada como desvio para `catch`.

**Caminhos básicos independentes:**

1. Entrada → inicialização → abertura do CSV → falha de E/S → `catch` → retorno.
2. Entrada → inicialização → abertura → condição do laço falsa → retorno.
3. Entrada → inicialização → abertura → laço verdadeiro → produto encontrado → conversão da quantidade → `break` → retorno.
4. Entrada → inicialização → abertura → laço verdadeiro → produto não encontrado → nova avaliação do laço → término do arquivo → retorno.

Os caminhos representam um conjunto básico linearmente independente, e não todas as combinações ou repetições possíveis do laço.

### 5.2. Método registrarSaida(String codigo, int quantidade)

**Diagrama de fluxo:**

![Grafo do método registrarSaida](Caixa%20Branca/Diagramas/Registrar%20sa%C3%ADda.jpeg)

**Contagem do grafo:**

| Elemento | Quantidade |
|---|---:|
| Nós (N), incluindo entrada e saída | 9 |
| Arestas (E), incluindo entrada e saída | 10 |
| Componentes conectados (P) | 1 |

Cálculo:

\[
V(G) = 10 - 9 + 2(1) = 3
\]

**Complexidade ciclomática: 3.**

A conferência alternativa considera dois pontos de desvio: a condição `quantidade <= disponivel` e o tratamento de `IOException` na operação de escrita. Somando a região-base, o resultado é três.

**Convenções e exceções modeladas:**

- O método começa chamando `consultarQuantidade(codigo)` para obter o saldo disponível.
- Se a quantidade solicitada não for menor ou igual ao saldo, o método retorna `false`.
- Se a condição for verdadeira, tenta abrir e escrever no arquivo de movimentações.
- Uma `IOException` durante a operação conduz ao `catch` e, em seguida, ao retorno `false`.
- Em caso de sucesso, atualiza `ultimaMovimentacao` e retorna `true`.
- O grafo representa o `IOException` tratado no próprio método. Exceções não capturadas que possam ocorrer na chamada de `consultarQuantidade()` não foram adicionadas como arestas locais desse grafo.

**Caminhos básicos independentes:**

1. Entrada → consulta do saldo → condição falsa → retorno `false`.
2. Entrada → consulta do saldo → condição verdadeira → abertura/escrita com sucesso → atualização da última movimentação → retorno `true`.
3. Entrada → consulta do saldo → condição verdadeira → falha de E/S → `catch` → retorno `false`.

Os caminhos foram definidos com base na estrutura de controle da versão original.

## 6. Etapa 2 — Matriz de casos de teste

Os testes foram implementados em `Testes/ExecutarTestes.java`. A suíte executa cenários na versão revisada e demonstra dois comportamentos problemáticos da versão original.

Os arquivos e diretórios de teste são temporários e isolados para evitar que os cenários interfiram uns nos outros.

| ID | Método / implementação | Entrada e pré-condição | Resultado esperado | Resultado observado |
|---|---|---|---|---|
| CT01 | Revisado — `consultarQuantidade` | CSV com `P01;15`; consultar `P01` | Retornar 15 | Passou |
| CT02 | Revisado — `consultarQuantidade` | CSV com `P01;15`; consultar código inexistente | Retornar 0 | Passou |
| CT03 | Revisado — `consultarQuantidade` | Arquivo CSV inexistente | Lançar `NoSuchFileException` | Passou |
| CT04 | Revisado — `consultarQuantidade` | Arquivo CSV vazio | Retornar 0 | Passou |
| CT05 | Revisado — `consultarQuantidade` | Linha `P01;abc` | Lançar `IllegalStateException` | Passou |
| CT06 | Revisado — `registrarSaida` | Saldo 15; retirar 6 unidades | Retornar `true`, saldo 9 e registrar movimentação | Passou |
| CT07 | Revisado — `registrarSaida` | Saldo 5; retirar 10 unidades | Retornar `false` e manter saldo 5 | Passou |
| CT08 | Revisado — `registrarSaida` | Saldo 15; retirar 15 unidades | Retornar `true` e saldo 0 | Passou |
| CT09 | Revisado — `registrarSaida` | Quantidade de saída igual a zero | Lançar `IllegalArgumentException` | Passou |
| CT10 | Revisado — `registrarSaida` | Arquivo de movimentações representado por diretório, forçando falha de escrita | Lançar `IOException` e restaurar saldo original | Passou |
| LEG01 | Original — `consultarQuantidade` | Arquivo de estoque inexistente | Demonstrar o comportamento legado: retorno silencioso de 0 | Passou (comportamento legado reproduzido) |
| LEG02 | Original — `registrarSaida` | Saldo 10; registrar saída de 0 | Demonstrar que o legado aceita indevidamente a saída zero | Passou (comportamento legado reproduzido) |

**Interpretação dos resultados:** os 12 casos foram concluídos com sucesso na execução registrada. Nos casos `LEG01` e `LEG02`, “Passou” significa que o teste confirmou a reprodução do comportamento problemático do código original; não significa que o comportamento legado seja correto.

### 6.1. Evidências

As saídas de execução estão disponíveis na pasta `Evidências/`, especialmente no arquivo `Excuç╞o dos testes 2.txt`.

O registro final apresenta:

```text
=== RESUMO ===
Total: 12 | Passaram: 12 | Falharam/Falhas-esperadas-legado: 0
BUILD SUCCESSFUL
```

O resultado demonstra que os dez testes da versão revisada e as duas verificações do comportamento legado foram executados sem falha de asserção na execução documentada.

### 6.2. Condições externas e estratégias de teste

Os testes utilizam arquivos e diretórios temporários para simular diferentes condições do sistema de arquivos. A falha de escrita do arquivo de movimentações é induzida criando um diretório com o mesmo caminho esperado para o arquivo, provocando uma `IOException`.

Essa estratégia evita depender de um servidor ou serviço externo. Os caminhos personalizados recebidos pelo construtor da versão revisada também permitem isolar os testes.

## 7. Etapa 3 — Reprodução, refatoração e execução

A implementação original foi preservada sem alterações em `Original/EstoqueArquivo.java`. A versão revisada foi desenvolvida separadamente em `Revisado/EstoqueArquivo_Revisado.java`.

### 7.1. Correções implementadas

| Aspecto | Código original | Código revisado |
|---|---|---|
| Caminhos dos arquivos | Fixos no código | Configuráveis por `Path` no construtor |
| Validação do código | Não valida nulo ou vazio | Valida e normaliza o código |
| Validação do CSV | Acessa colunas sem validar a estrutura | Valida formato e quantidade |
| Quantidade inválida | Pode gerar erro não tratado | Trata valores inválidos e negativos |
| Leitura e escrita | Usa leitores/escritores sem fechamento explícito | Utiliza operações da API `Files` |
| Erros de E/S | Exceções ignoradas | Exceções propagadas ao chamador |
| Saída de estoque | Não atualiza o saldo do CSV | Desconta a quantidade do estoque |
| Quantidade de saída | Permite zero | Exige quantidade maior que zero |
| Integridade da atualização | Não possui rollback | Tenta restaurar o CSV se a gravação do histórico falhar |
| Substituição do CSV | Não aplicável | Usa arquivo temporário e tenta movimentação atômica |

### 7.2. Melhorias de confiabilidade

A versão revisada utiliza `Files.readAllLines()` para leitura do CSV em UTF-8, valida os registros e rejeita produtos duplicados. A atualização do estoque é feita por arquivo temporário, com tentativa de `ATOMIC_MOVE` e alternativa sem atomicidade quando o sistema de arquivos não oferece suporte.

Na gravação do histórico, se ocorrer `IOException`, a implementação tenta restaurar o conteúdo anterior do estoque. Caso a restauração também falhe, a exceção de rollback é adicionada como exceção suprimida à falha original.

O atributo `ultimaMovimentacao` só é atualizado depois que a gravação do histórico é concluída com sucesso.

### 7.3. Complexidade ciclomática da versão revisada

Os valores de complexidade apresentados neste relatório foram calculados sobre os métodos do **código original**, pois essa é a exigência da atividade para a Etapa 2.

A versão revisada alterou a estrutura de controle, adicionando validações, laços e tratamentos de erro. Portanto, seus valores de complexidade podem ser diferentes. Não foi apresentada uma contagem formal dos grafos da versão revisada neste material, pois os diagramas fornecidos correspondem à versão original.

## 8. Limitações

- Os testes foram executados em ambiente local, com arquivos temporários, sem dependência de banco de dados ou serviço externo.
- A falha de escrita foi simulada por meio de um diretório no caminho esperado para o arquivo de movimentações.
- O rollback é uma tentativa de recuperação: uma falha simultânea na gravação do histórico e na restauração do CSV ainda pode exigir recuperação manual.
- A movimentação atômica depende do suporte do sistema de arquivos; a implementação possui alternativa quando esse recurso não está disponível.
- Os grafos e os cálculos de complexidade deste relatório referem-se à implementação original, não à revisada.
- A execução documentada comprova os cenários listados na matriz; não representa uma prova de ausência de todos os defeitos possíveis.

## 9. Conclusão

A análise do código legado identificou problemas relevantes de validação, tratamento de exceções, gerenciamento de arquivos e consistência dos dados. O comportamento original poderia retornar uma quantidade zero sem informar uma falha de leitura, aceitar uma saída de quantidade zero e deixar de atualizar o saldo do estoque.

A modelagem dos dois métodos principais resultou em complexidade ciclomática **4** para `consultarQuantidade()` e **3** para `registrarSaida()`, considerando os nós, arestas e convenções explicitados neste relatório.

A versão revisada implementou validações de entrada e do CSV, tratamento explícito de falhas de E/S, atualização do saldo, gravação do histórico e tentativa de rollback. Os 12 casos registrados foram executados com sucesso, incluindo testes que reproduzem comportamentos problemáticos da versão original.

Dessa forma, o trabalho demonstra a aplicação de análise estática, modelagem de fluxo de controle, cálculo de complexidade ciclomática, identificação de caminhos básicos, testes e refatoração de código Java legado.

## 10. Referências

- Material e instruções da atividade disponibilizados pelo professor.
- OpenAI. ChatGPT — ferramenta de apoio à análise, organização e elaboração da documentação.
- Google. Gemini — ferramenta de inteligência artificial utilizada como apoio durante o desenvolvimento da atividade.
- PlantUML. Documentação oficial. Disponível em: https://plantuml.com/

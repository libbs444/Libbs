# Meus Arquivos POCO C71

Gerenciador de arquivos Android em Kotlin, sem bibliotecas ou serviços Samsung.

## Recursos presentes no código
- Escolha de uma pasta pelo seletor oficial de documentos do Android (SAF).
- Permissão persistente para a pasta escolhida.
- Navegação por pastas e retorno à pasta anterior.
- Pesquisa por nome dentro da pasta aberta.
- Abrir e compartilhar arquivos usando aplicativos instalados.
- Criar pastas, renomear e excluir itens.
- Copiar e mover arquivos e pastas, com cópia recursiva e tratamento de nomes repetidos.
- Favoritos para arquivos.
- Análise simples da quantidade de arquivos, pastas e tamanho total.

## Limitações atuais
- Favoritos salvam arquivos; pastas favoritas ainda não são suportadas.
- Pesquisa atua somente na pasta atual.
- Ainda não há criação ou extração de arquivos compactados.
- Categorias automáticas e análise por tipo de arquivo não estão implementadas nesta versão.
- O seletor Android pode não permitir acesso a algumas pastas protegidas. Cartões SD e USB dependem do suporte do provedor de documentos do aparelho.
- A movimentação copia primeiro e depois solicita a exclusão da origem; o Android/provedor pode impedir a exclusão.
- A operação de cópia ainda não tem porcentagem nem cancelamento.

## Compilação
- JDK 17
- Android SDK Platform 35
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- minSdk 26, targetSdk 34

O workflow em `.github/workflows/android.yml` tenta compilar um APK de depuração e publicar o artefato na aba **Actions**. A execução mais recente ainda terminou com falha antes de criar um job; portanto, o APK ainda não foi gerado nem validado.

## Segurança
O app não solicita acesso irrestrito ao armazenamento. O usuário escolhe a pasta e concede as permissões no seletor do Android. Teste primeiro com cópias de arquivos, não com os únicos exemplares de documentos importantes.

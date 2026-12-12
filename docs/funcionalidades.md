# Funcionalidades e comportamentos

Cada seção descreve o comportamento atual. Se o código mudar, reescreva a seção no mesmo trabalho. Diga o que o usuário faz e o que a bike recebe.

## Conectar

A tela Conectar varre BLE por 15 s, sem filtro de nome, e lista aparelhos FTMS primeiro. Escolher um aparelho só conecta.

Comportamento:

- A bike envia métricas assim que a conexão fica pronta.
- O app pede controle (`0x00`) para poder mudar a carga depois.
- O app **não** manda start. O painel da bike permanece parado.
- Reconexão automática usa o último endereço, se o interruptor estiver ligado.
- Outro app (Zwift, Kinomap) segurando o controle responde `0x05`. A mensagem pede para fechar esse app.
- A bike só anuncia o rádio depois de pedalar ou de receber USB-C 5 V de pelo menos 2 A.

## Treino livre

Tela inicial. Velocidade em destaque. Cadência, potência, calorias (uma casa decimal), distância, tempo, frequência cardíaca e peso da marcha.

Comportamento:

- **Iniciar bike** abre a sessão local e manda start (`0x07`) para o painel da bike. Antes disso, tempo, distância e calorias não acumulam. A velocidade ao vivo continua aparecendo.
- **Encerrar pedal** fecha a sessão, pausa a música e manda stop (`0x08 0x01`).
- **Zerar** encerra a sessão aberta e limpa os contadores.
- O controle de peso (+/− e a barra) chama `requestLevel`. As borboletas da bike atualizam o mesmo número na tela: como não há treino guiado, `targetLevel` acompanha a marcha lida.
- A marcha lida vem do campo de resistência do Indoor Bike Data e do status `0x07`.

## Treino em barras

O percurso é um gráfico de barras. A largura segue a duração do bloco e a altura segue o nível. Uma trilha sob a barra do bloco atual enche com o tempo daquele bloco. Métricas ao vivo, inclusive calorias, ficam menores que no treino livre.

Comportamento:

- **Iniciar treino** abre a sessão com o nome do treino, manda start e, depois que a bike aceita, manda o peso do **primeiro** bloco. A ordem importa: carga antes do start é ignorada quando a bike está no peso 1, e o app não pode marcar esse nível como já enviado.
- A cada troca de bloco, o app manda o nível do bloco, a menos que a pessoa tenha alterado o peso naquele bloco (`nudge` / barra). A alteração manual trava o bloco para o plano não sobrescrever.
- Borboleta durante o treino **não** é reenviada para a bike. O gráfico compara o nível real com o plano: acima pinta a barra de perigo e escreve “+N acima”; abaixo pinta de menta e escreve “N abaixo”.
- **Pausar** pausa o relógio, a música, as calorias e manda pause (`0x08 0x02`). **Continuar** retoma e manda start de novo.
- **Encerrar**, ou o treino chegar ao fim, manda stop (`0x08 0x01`) e fecha a sessão. O gráfico permanece até Encerrar se o percurso terminou sozinho.
- Desconectar no meio de um treino em andamento pausa o relógio e a música. Sem link não há como mandar stop.

## Editor de treinos

Um treino é uma lista de blocos: nome, duração e nível. **Novo treino** fica no topo da lista e abre o editor vazio.

**Restaurar exemplos** fica no fim, em destaque vermelho, e explica que os treinos criados e as alterações nos exemplos serão apagados. Só substitui a lista pelos quatro originais (Intervalado 6 tiros, Subidas, Pirâmide, Ritmo constante) depois da confirmação **Apagar e restaurar**. Cancelar não muda nada. Se o treino em andamento era personalizado e some da lista, o app encerra esse treino e manda stop para a bike. Escolher um treino abre a tela de barras, sem iniciar a bike.

## Pessoas

Campos: nome, sexo, ano de nascimento, peso atual (kg), altura (cm), peso desejado (kg). Sexo, idade e altura entram no metabolismo basal (Mifflin-St Jeor), mostrado no cartão. O peso atual entra nas calorias do pedal. A meta mostra quantos quilos faltam.

Comportamento:

- **Nova pessoa** e **Editar** abrem um modal. A lista não contém o formulário. Cancelar ou toque fora fecha sem gravar.
- Apagar remove a pessoa e o histórico dela neste tablet.
- Trocar de pessoa é na gaveta lateral, na lista sob “Pessoa”. A pessoa marcada vale para as calorias e para o histórico.
- Sem pessoa selecionada, a sessão longa mostra que é preciso cadastrar alguém para guardar o treino. As calorias ainda contam pela potência.

## Histórico

Filtro pela pessoa selecionada. Um registro entra ao encerrar se durou pelo menos 15 segundos. Guarda início, duração, distância, calorias com uma casa decimal, médias de velocidade, potência e cadência, e o título (`Livre` ou o nome do treino).

**Tirar** pede confirmação e apaga só aquele pedal do tablet. A soma do cartão e os gráficos de desempenho deixam de contá-lo. Apagar a pessoa continua removendo o histórico inteiro dela.

## Desempenho

Tela na gaveta, também aberta por **Ver desempenho** no histórico. Usa só os pedais da pessoa selecionada.

- **Diário:** 14 dias até hoje, inclusive os dias sem pedal.
- **Semanal:** 8 semanas, cada uma começando na segunda-feira. O rótulo é o dia dessa segunda.
- **Mensal:** 6 meses.
- Métricas: calorias (uma casa decimal), distância e tempo em minutos.
- A barra vazia fica baixa e sem número. O total em cima é a soma das barras visíveis, não o histórico inteiro fora da janela.

## Música

Cinco faixas de treino já vêm na lista (Kevin MacLeod, CC BY 4.0). O card mostra o crédito. **Carregar** acrescenta áudios do tablet. O play automático acontece ao iniciar um treino guiado, se houver faixas. Play, pause, anterior e próxima funcionam nas duas telas de pedal. Encerrar ou pausar o treino pausa o áudio.

## Demonstração

Na conexão, a demonstração simula cadência, velocidade e potência sem Bluetooth. Start e stop locais acontecem; comandos FTMS não são enviados.

## Gaveta

O ícone de menu abre um painel pela esquerda, por cima do conteúdo, com escurecimento do resto. Um toque fora fecha. Itens: Livre, Treino, Pessoas, Histórico, Desempenho, Conectar (ou Bike, se já estiver pronta) e a lista de pessoas. O voltar do sistema fecha a gaveta antes de sair da tela.

## O que não fazer

- Não mandar `OP_START` na conexão.
- Não marcar um nível como enviado (`lastSentLevel`) antes de o start concluir, se esse nível ainda precisa ser aplicado.
- Não embutir música comercial. Faixa nova embutida precisa de licença que permita redistribuir no APK e de crédito na tela.
- Não gravar histórico na nuvem. O armazenamento deste app é o tablet.

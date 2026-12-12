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

Um treino é uma lista de blocos: nome, duração e nível. A lista é da pessoa selecionada. Trocar de pessoa na gaveta troca a lista e o treino escolhido. Quem ainda não tem lista recebe os quatro exemplos. A lista antiga, de antes dessa separação, fica com a pessoa que estava selecionada na hora da atualização.

**Novo treino** fica no topo da lista e abre o editor vazio. **Falar treino** abre a tela de voz.

**Restaurar exemplos** fica no fim, em destaque vermelho, e explica que os treinos daquela pessoa e as alterações nos exemplos dela serão apagados. As outras pessoas não mudam. Só substitui a lista dela pelos quatro originais (Intervalado 6 tiros, Subidas, Pirâmide, Ritmo constante) depois da confirmação **Apagar e restaurar**. Cancelar não muda nada. Se o treino em andamento era personalizado e some da lista, o app encerra esse treino e manda stop para a bike. Escolher um treino abre a tela de barras, sem iniciar a bike.

## Falar treino

A pessoa fala com a OpenAI (`gpt-6.3-astra`) para montar treinos. O reconhecimento de voz (pt-BR) transcreve no próprio aparelho. Só o texto segue para a OpenAI. O áudio não é enviado.

Cada pedido manda o perfil da pessoa selecionada (nome, sexo, idade, peso, altura, meta e a diferença até a meta) e a conversa já acontecida nesta montagem. A OpenAI não deve perguntar de novo o que o perfil ou a conversa já responderam. Se o objetivo ainda não estiver claro, ela devolve uma pergunta e nenhum treino. Quando der para decidir, devolve um treino, ou mais de um (até 4) se isso cumprir melhor o objetivo.

Cada treino vem com o nome, os blocos (duração e peso de 1 a 32), o texto **Por que este treino** e o texto **Embasamento**. Treino sem esses dois textos é descartado.

Comportamento:

- A tela mostra de quem é a conversa. Sem pessoa selecionada, pede para escolher na gaveta e não chama a OpenAI.
- **Falar** pede o microfone e preenche o campo da fala atual. **Parar** encerra a escuta. O texto pode ser corrigido antes de **Enviar**.
- A conversa fica na memória enquanto o app está aberto. Trocar de pessoa, apagar a pessoa da conversa ou **Nova conversa** zera essa memória. Voltar da tela não zera. A memória não é gravada no tablet.
- A chave da OpenAI fica em **Configurações**. Sem chave, **Enviar** não chama a rede e pede para abrir **Configurações** na gaveta.
- **Revisar** abre o editor com aquele treino, ainda sem gravar. **Guardar** grava um treino na lista da pessoa. **Guardar todos** grava a leva e abre a lista. O editor e a lista mostram a importância quando ela existe.
- Voltar nessa tela cancela o pedido em andamento. A bike não recebe carga nem start.

## Pessoas

Campos: nome, sexo, ano de nascimento, peso atual (kg), altura (cm), peso desejado (kg). Sexo, idade e altura entram no metabolismo basal (Mifflin-St Jeor), mostrado no cartão. O peso atual entra nas calorias do pedal. A meta mostra quantos quilos faltam.

Comportamento:

- **Nova pessoa** e **Editar** abrem um modal. A lista não contém o formulário. Cancelar ou toque fora fecha sem gravar.
- Apagar remove a pessoa, o histórico dela e os treinos dela neste tablet.
- Trocar de pessoa é na gaveta lateral, na lista sob “Pessoa”. A pessoa marcada vale para as calorias, o histórico e a lista de treinos.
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

## Configurações

Item **Configurações** na gaveta, depois de Conectar (ou Bike). Voltar leva ao painel, como Pessoas e Histórico.

A pessoa cola a chave no campo **Chave da OpenAI**. O campo começa vazio: a chave já gravada não volta para a tela. O app mostra que a chave fica só neste tablet.

- **Guardar chave** grava o texto do campo nas preferências deste tablet. Com o campo vazio, a chave que já existe permanece.
- **Apagar chave** aparece quando já há chave e remove essa chave do tablet.

## Gaveta

O ícone de menu abre um painel pela esquerda, por cima do conteúdo, com escurecimento do resto. Um toque fora fecha. Itens: Livre, Treino, Pessoas, Histórico, Desempenho, Conectar (ou Bike, se já estiver pronta), Configurações e a lista de pessoas. O voltar do sistema fecha a gaveta antes de sair da tela.

## O que não fazer

- Não mandar `OP_START` na conexão.
- Não marcar um nível como enviado (`lastSentLevel`) antes de o start concluir, se esse nível ainda precisa ser aplicado.
- Não embutir música comercial. Faixa nova embutida precisa de licença que permita redistribuir no APK e de crédito na tela.
- Não gravar histórico na nuvem. O armazenamento deste app é o tablet.
- Não misturar a lista de treinos de duas pessoas. Não mandar o áudio para a OpenAI: só o texto transcrito. Não escrever a chave da OpenAI em log.

"""Todos os textos do mod, em portugues e ingles. Uso: python gerar_textos.py"""
import json, pathlib
RES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
T = {}


def t(chave, pt, en):
    assert chave not in T, chave
    T[chave] = (pt, en)


def falas(chave, *pares):
    for i, (pt, en) in enumerate(pares, 1):
        t(f"lastsignal.fala.{chave}.{i}", pt, en)


t("generator.lastsignal.mata", "Último Sinal: Sombra na Mata", "Last Signal: Shadow in the Woods")
t("itemGroup.lastsignal", "Último Sinal", "Last Signal")
t("lastsignal.nome", "ÚLTIMO SINAL", "LAST SIGNAL")
t("lastsignal.final.1", "FINAL 1", "ENDING 1")
t("lastsignal.final.3", "FINAL 3", "ENDING 3")
t("lastsignal.fim.3", "Ele alcançou você antes da estrada. O Pipoca ainda espera na porta.", "He caught you before the road. Pipoca is still waiting by the door.")
t("lastsignal.final.2", "FINAL 2", "ENDING 2")
t("lastsignal.fim.1", "O dinheiro caiu na conta. Mas o Pipoca ficou esperando você voltar.", "The money is in your account. But Pipoca is still waiting for you to come home.")
t("lastsignal.fim.2", "O Pipoca vai ser operado. Mas o Miller sabe onde você está.", "Pipoca will get his surgery. But Miller knows where you are.")
t("entity.lastsignal.gigante", "O que mora no fundo", "What lives at the bottom")
t("entity.lastsignal.carro", "Carro", "Car")
t("entity.lastsignal.observador", "Observador", "Watcher")
for n, pt, en in (("lampiao", "Lampião", "Oil lamp"), ("lampada", "Lâmpada", "Light bulb"), ("caixa_equipamento", "Caixa de equipamento", "Equipment crate"),
                  ("caixa_entrega", "Caixa de entrega", "Delivery box"), ("pacote", "Encomenda", "Package"), ("terra_remexida", "Terra remexida", "Disturbed soil"), ("sino", "Sino da igreja", "Church bell"), ("porta_cabana", "Porta da cabana", "Cabin door"), ("porta_casa", "Porta velha", "Old door")):
    t("block.lastsignal." + n, pt, en)
for n, pt, en in (("detector", "Detector básico", "Basic detector"), ("detector_agua", "Detector de água", "Water detector"), ("detector_sinais", "Detector de sinais estranhos", "Strange signal detector"), ("lanterna", "Lanterna", "Flashlight"), ("pa", "Pá", "Shovel"), ("celular", "Celular", "Cell phone"),
                  ("foto_1991", "Fotografia de 1991", "Photograph from 1991"), ("moeda_antiga", "Moeda antiga", "Old coin"), ("pregos_tortos", "Pregos tortos", "Bent nails"),
                  ("lata_enferrujada", "Lata enferrujada", "Rusty can"), ("ferradura", "Ferradura", "Horseshoe"), ("chave_velha", "Chave velha", "Old key"), ("fivela", "Fivela de cinto", "Belt buckle"), ("colher", "Colher torta", "Bent spoon"), ("anzol", "Anzol enferrujado", "Rusty fishhook"),
                  ("relogio_parado", "Relógio parado", "Stopped watch"), ("metade_medalhao", "Metade de um medalhão", "Half of a medallion"), ("cilindro", "Cilindro de ar", "Air tank"), ("oculos_mergulho", "Óculos de mergulho", "Diving goggles"), ("medalhao", "Medalhão", "Medallion")):
    t("item.lastsignal." + n, pt, en)
for i, (pt, en) in enumerate((("Atenda o celular", "Answer the cell phone"), ("Pegue a pá e a lanterna", "Take the shovel and the flashlight"), ("Ache as moedas no campo: %s de 5", "Find the coins in the field: %s of 5"),
                              ("Atenda o celular", "Answer the cell phone"), ("Procure mais uma vez no campo", "Search the field one more time"), ("Volte para a cabana", "Go back to the cabin"),
                              ("Atenda o celular", "Answer the cell phone"), ("Atenda o celular", "Answer the cell phone"), ("Deixe as moedas na caixa da varanda", "Leave the coins in the box on the porch"), ("Durma até amanhecer", "Sleep until morning"),
                              ("Atenda o celular", "Answer the cell phone"), ("Vá até a casa no meio da mata", "Go to the house in the woods"), ("Ache a chave enterrada no quintal da casa", "Find the key buried in the yard of the house"), ("Durma até amanhecer", "Sleep until morning"),
                              ("Atenda o celular", "Answer the cell phone"), ("Vá até a vila velha", "Go to the old village"), ("Abra a igreja com a chave velha", "Open the church with the old key"), ("Leia o livro no altar", "Read the book on the altar"),
                              ("Ache a metade do medalhão no cemitério", "Find half of the medallion in the graveyard"), ("Atenda o celular", "Answer the cell phone"), ("Volte para a cabana e durma até amanhecer", "Go back to the cabin and sleep until morning"),
                              ("Atenda o celular", "Answer the cell phone"), ("Compre o detector de água e pegue a caixa na varanda", "Buy the water detector and take the box on the porch"), ("Vá até a lagoa", "Go to the pond"), ("Pegue o cilindro de ar e os óculos na ponta do píer", "Take the air tank and the goggles at the end of the pier"),
                              ("Ache a outra metade no fundo da lagoa", "Find the other half at the bottom of the pond"), ("Saia do buraco! Suba até a superfície", "Get out of the hole! Swim up to the surface"), ("Atenda o celular", "Answer the cell phone"),
                              ("Entregue o medalhão na varanda, ou jogue no poço", "Deliver the medallion on the porch, or throw it into the pit"), ("Você concluiu o jogo. Final 1 de 3", "You finished the game. Ending 1 of 3"), ("Tem uma mensagem nova do Sr. Miller", "There is a new message from Mr. Miller"), ("Corra até o seu carro", "Run to your car"), ("Você concluiu o jogo. Final 2 de 3", "You finished the game. Ending 2 of 3"), ("Você concluiu o jogo. Final 3 de 3", "You finished the game. Ending 3 of 3"))):
    t(f"lastsignal.passo.{i}", pt, en)
t("lastsignal.como.1", "A caixa fica ao lado da porta.", "The crate is next to the door.")
t("lastsignal.como.2", "O campo está no mapa do celular. Lá, segure o detector: ele aponta para o metal. Cave com a pá.", "The field is on your phone's map. There, hold the detector: it points to the metal. Dig with the shovel.")
t("lastsignal.como.5", "O mapa do celular mostra o caminho.", "Your phone's map shows the way.")
t("lastsignal.como.11", "Abra o Mapa no celular e siga a linha azul.", "Open the Map on your phone and follow the blue line.")
t("lastsignal.como.12", "Segure o detector: ele aponta para o metal, e nem todo metal é a chave.", "Hold the detector: it points to metal, and not every metal is the key.")
t("lastsignal.como.15", "Abra o Mapa no celular e siga a linha azul.", "Open the Map on your phone and follow the blue line.")
t("lastsignal.como.16", "A igreja fica no fim da rua. É a construção de pedra com a torre.", "The church is at the end of the street. It is the stone building with the tower.")
t("lastsignal.como.17", "O altar fica no fundo da igreja.", "The altar is at the back of the church.")
t("lastsignal.como.18", "O cemitério fica ao lado da igreja. Passe o detector entre os túmulos.", "The graveyard is next to the church. Sweep the detector between the graves.")
t("lastsignal.como.22", "Abra Compras no celular. A caixa chega na hora.", "Open Shop on your phone. The box arrives right away.")
t("lastsignal.como.23", "Abra o Mapa no celular e siga a linha azul.", "Open the Map on your phone and follow the blue line.")
t("lastsignal.como.24", "Com o cilindro, o ar dura muito mais. Com os óculos, você enxerga mais longe na água.", "With the tank, your air lasts much longer. With the goggles, you see farther under water.")
t("lastsignal.como.25", "Vista os óculos e o cilindro. Mergulhe com o detector na mão e cave no fundo com a pá.", "Put on the goggles and the tank. Dive holding the detector and dig the bottom with the shovel.")
t("lastsignal.como.28", "Serve o poço da vila ou o do meio da lagoa. Segure o medalhão e largue ele na água.", "The village well or the pit in the middle of the pond will do. Hold the medallion and drop it in the water.")
t("lastsignal.passo.-1", "Vá até a cabana", "Go to the cabin")
t("lastsignal.passo.carro", "Pegue o detector de metais no carro", "Take the metal detector from the car")
t("lastsignal.acao.detector", "Pegar o detector", "Take the detector")
t("lastsignal.como.-1", "Siga a trilha. O mapa do celular mostra o caminho.", "Follow the trail. Your phone's map shows the way.")
t("lastsignal.esconda", "Objetivo: se esconda", "Objective: hide")
t("lastsignal.final.0", "Ele achou você", "He found you")
t("lastsignal.fim.0", "Corra para fora da igreja e se esconda.", "Run out of the church and hide.")
t("lastsignal.como.31", "Siga a seta e os lampiões acesos. Não pare e não olhe para trás.", "Follow the arrow and the lit lanterns. Do not stop and do not look back.")
t("lastsignal.acao.foto", "Pegar a foto", "Take the photo")
t("lastsignal.acao.ler", "Ler o livro", "Read the book")
t("lastsignal.acao.destrancar", "Usar a chave velha", "Use the old key")
t("lastsignal.quem.l", "O livro:", "The book:")
t("lastsignal.estrada", "Seu carro: %s m", "Your car: %s m")
t("lastsignal.detector.aqui", "Cave aqui", "Dig here")
t("lastsignal.detector.estranho", "Tem alguma coisa aqui", "There is something here")
t("lastsignal.detector.longe", "%s m", "%s m")
t("lastsignal.como.ligacao", "Segure o celular e use para abrir.", "Hold the phone and use it to open.")
t("lastsignal.como.4", "Vem da beira da mata, no fundo do campo.", "It comes from the edge of the woods, at the back of the field.")
t("key.lastsignal.zoom", "Zoom (segure; a bolinha do mouse aproxima)", "Zoom (hold; the mouse wheel zooms in)")
t("key.lastsignal.lanterna", "Ligar ou desligar a lanterna", "Turn the flashlight on or off")
t("lastsignal.lanterna.ligar", "%s: ligar a lanterna", "%s: flashlight on")
t("lastsignal.lanterna.desligar", "%s: desligar a lanterna", "%s: flashlight off")
t("lastsignal.acao.atender", "Atender", "Answer")
t("lastsignal.acao.pegar", "Pegar tudo", "Take everything")
t("lastsignal.acao.abrir", "Abrir a caixa", "Open the box")
t("lastsignal.acao.entregar", "Entregar", "Deliver")
t("lastsignal.quem.m", "Sr. Miller:", "Mr. Miller:")
t("lastsignal.quem.r", "Mensagem do Sr. Miller:", "Message from Mr. Miller:")
t("lastsignal.quem.c", "Motorista:", "Driver:")
for n, linhas in ((0, (("PROPRIEDADE", "MILLER"), ("PARTICULAR", "PROPERTY"), ("MILLER", ""))), (1, (("NÃO", "DO NOT"), ("ENTRE", "ENTER"), ("", "")))):
    for i, (pt, en) in enumerate(linhas): t(f"lastsignal.placa.{n}.{i}", pt, en)
falas("jogou", ("Poxa. Você não devia ter feito isso.", "Oh, come on. You really shouldn't have done that."), ("Era só me entregar o medalhão. Só isso.", "All you had to do was give me the medallion. That's it."), ("Agora eu quero ver você chegar no seu carro.", "Now let's see you make it to your car."))
falas("partida", ("A chave, a chave... cadê a chave do carro? Aqui!", "The key, the key... where's the car key? Here!"), ("Pega, vai! Pega, pelo amor de Deus!", "Come on, start! Start, for God's sake!"), ("Ele tá na estrada! Tá bem atrás de mim!", "He's on the road! He's right behind me!"),
      ("Era o Miller. Esse tempo todo era ele: no telefone e lá na mata.", "It was Miller. This whole time it was him: on the phone and out in the woods."),
      ("Por isso que ele não envelhece. Sempre aparece alguém precisando de dinheiro pra cavar pra ele. Tipo eu.", "That's why he never gets old. There's always someone who needs money to dig for him. Like me."),
      ("Mas o medalhão voltou pro poço. Acabou, né? Tem que ter acabado.", "But the medallion is back in the pit. It's over, right? It has to be over."),
      ("E pra minha mãe, eu falo o quê? \"Oi, mãe, fugi de um monstro de cinco metros\"?", "And what do I tell my mom? \"Hi, Mom, I just ran from a sixteen-foot monster\"?"),
      ("Quer saber? Melhor nem contar. Já acabou mesmo, e ela ia ficar um mês sem dormir.", "You know what? Better not tell her. It's all over anyway, and she wouldn't sleep for a month."),
      ("Se ela perguntar, foi um trabalho puxado e pronto.", "If she asks, it was a rough job and that's that."),
      ("E o dinheiro da cirurgia tá na conta! Aguenta aí, Pipoca. Tô chegando.", "And the surgery money is in the bank! Hang in there, Pipoca. I'm on my way."))
falas("mae", ("Ouvi o carro daqui! Ai, que bom que você chegou. Senta, fiz café. O Pipoca tá ali, ó, te esperando.", "I heard the car! Oh, I'm so glad you're here. Sit down, I made coffee. Look, Pipoca's been waiting for you."), ("Valeu, mãe. Consegui o dinheiro! Dá pra pagar a cirurgia do Pipoca.", "Thanks, Mom. I got the money! We can pay for Pipoca's surgery."),
      ("Ai, graças a Deus! Mas e você, tá bem? Você tá meio estranho.", "Oh, thank God! But what about you, are you okay? You seem a little off."), ("Tô sim, mãe. É que o trabalho foi bem puxado.", "I'm fine, Mom. It was just a really rough job."))
t("lastsignal.quem.mae", "Mãe:", "Mom:")
t("entity.lastsignal.mae", "Mãe", "Mom")
t("block.lastsignal.cafe", "Café", "Coffee")
t("lastsignal.quem.q", "Você:", "You:")
t("lastsignal.quem.d", "Desconhecido:", "Unknown:")
falas("contrato", ("Opa, boa tarde! Aqui é o Miller. E aí, a viagem foi tranquila?", "Hey, good afternoon! Miller here. So, how was the drive?"),
      ("A cabana é velhinha, mas a cama é boa e a luz funciona. Quase sempre, né.", "The cabin's pretty old, but the bed is good and the lights work. Well, most of the time."),
      ("Pode largar o carro aí onde você parou. Ninguém vai mexer. Não mora ninguém por aqui.", "You can leave the car right where you parked it. Nobody's going to touch it. Nobody lives around here."),
      ("Comprei esse terreno todo no mês passado: a mata, a vila velha e a lagoa.", "I bought this whole place last month: the woods, the old village and the pond."),
      ("É como a gente combinou: quatro trabalhos, 1.500 reais cada um. O primeiro é achar cinco moedas antigas no campo. Já marquei no seu mapa.", "Just like we agreed: four jobs, 1,500 reais each. The first one is finding five old coins in the field. I already marked it on your map."),
      ("Você trouxe o detector, né? A pá e a lanterna tão numa caixa do lado da porta.", "You brought your detector, right? The shovel and the flashlight are in a crate by the door."),
      ("Ah, e só mais uma coisa: volta pra cabana antes de escurecer. É sério.", "Oh, and one more thing: get back to the cabin before dark. I mean it."))
falas("viagem", ("Calma, Pipoca. Eu vou dar um jeito nisso.", "Hang on, Pipoca. I'm going to fix this."),
      ("Nove anos com esse cachorro. Achei ele filhotinho, dentro de uma caixa, na chuva, na porta do mercado.", "Nine years with that dog. I found him as a puppy, in a box, in the rain, outside the grocery store."),
      ("Vira-lata caramelo. Só parou de tremer quando roubou a minha pipoca. Aí o nome já veio pronto.", "A little caramel mutt. He only stopped shaking when he stole my popcorn. Pipoca means popcorn, so that was that."),
      ("Desde aquele dia ele dorme em cima do meu pé. Todo santo dia.", "He's slept on top of my feet ever since. Every single night."),
      ("Aí, na semana passada, ele parou de comer. O veterinário achou um caroço na barriga dele.", "Then last week he stopped eating. The vet found a lump in his belly."),
      ("Dá pra operar, e ele fica bom. Só que a cirurgia custa 5.500 reais. E eu não tenho nem 500.", "They can operate, and he'll be fine. But the surgery costs 5,500 reais. And I don't even have 500."),
      ("Aí me aparece esse anúncio do tal do Miller: quatro trabalhos com o detector, 1.500 reais cada um. Dá seis mil!", "And then I see this ad from some guy named Miller: four jobs with the detector, 1,500 reais each. That's six thousand!"),
      ("É bom demais pra ser verdade? É. Mas é pelo Pipoca. Eu ia até de graça.", "Too good to be true? Yeah. But it's for Pipoca. I'd go to the end of the world for him."),
      ("Ele ficou com a minha mãe. Quando eu saí, ele foi até o portão, devagarinho, e ficou me olhando ir embora.", "He's staying with my mom. When I left, he walked to the gate, really slowly, and just watched me go."),
      ("Quatro dias, garoto. Só quatro dias e eu volto.", "Four days, buddy. Just four days and I'll be back."))
falas("vinda", ("Opa, uma porteira de madeira. Deve ser aqui.", "Hey, a wooden gate. This must be it."),
      ("Tá, não posso esquecer o detector. Ficou ali no carro.", "Okay, can't forget the detector. It's still in the car."))
falas("com_detector", ("Boa, peguei. Agora é só seguir a trilha até a cabana.", "Got it. Now I just follow the trail to the cabin."))
falas("sem_detector", ("Opa, o detector ficou no carro. Sem ele não tem trabalho, e sem trabalho não tem cirurgia.", "Oops, the detector is still in the car. No detector, no job. And no job, no surgery."))
falas("porteira", ("Ué, a porteira... fechou sozinha?", "Huh, the gate... did it just close by itself?"), ("Ah, tanto faz.", "Eh, whatever."))
falas("carro", ("Ainda não dá pra ir embora. O Pipoca precisa desse dinheiro.", "I can't leave yet. Pipoca needs this money."))
falas("escondeu", ("Ufa... acho que ele foi embora. O livro falava do cemitério, do lado da igreja.", "Phew... I think he's gone. The book mentioned the graveyard, next to the church."))
falas("cinco", ("Olha só, cinco moedas! Mandou bem. Eu tava contando daqui.", "Look at that, five coins! Nice work. I was counting from here."), ("Só que já escureceu, né? Eu pedi pra você voltar antes.", "It's dark already, though. I did ask you to come back before that."),
      ("Ó, se o detector apitar de novo, deixa pra lá. Não cava. Só volta.", "Listen, if the detector beeps again, leave it. Don't dig. Just come back."), ("E se você vir alguém no meio das árvores... não joga a luz nele, tá?", "And if you see someone in the trees... don't shine your light at him, okay?"))
falas("agua", ("(Só dá pra ouvir água.)", "(All you can hear is water.)"), ("Não dá as moedas pra ele.", "Don't give him the coins."), ("Eu também trabalhei aí. Ele me ligava igualzinho.", "I worked there too. He used to call me just like that."),
      ("Ele nem liga pras moedas. Ele quer ver se você continua cavando quando mandam parar.", "He doesn't even care about the coins. He wants to see if you keep digging when you're told to stop."), ("Tem alguém na sua porta.", "There's someone at your door."))
falas("caixa", ("Calma, a luz já volta. Essa fiação é mais velha que eu. Quase.", "Relax, the light will be back in a second. That wiring is older than me. Almost."), ("Deixa as moedas na caixa de ferro da varanda, que os seus 1.500 caem na hora.", "Leave the coins in the iron box on the porch and your 1,500 goes through right away."),
      ("Amanhã tem outro. É numa casa que fica sozinha, lá no meio da mata.", "There's another one tomorrow. It's a house standing all alone, out in the middle of the woods."), ("Ah, e faz um favor? Não fica de papo com estranho no telefone.", "Oh, and do me a favor? Don't go chatting with strangers on the phone."))
falas("casa", ("Bom dia! Dormiu bem? Tenho mais 1.500 reais pra você hoje.", "Morning! Sleep okay? I've got another 1,500 reais for you today."),
      ("É aquela casa que eu te falei. Fica sozinha no meio da mata, faz anos que não mora ninguém lá.", "It's that house I told you about. All alone in the woods, nobody's lived there for years."),
      ("Já marquei no mapa do seu celular. É só ir seguindo a linha azul.", "I marked it on your phone's map. Just follow the blue line."),
      ("Chegando lá, passa o detector no quintal. Tem uma chave enterrada.", "When you get there, run the detector over the yard. There's a key buried there."),
      ("Eu só quero a chave. Se a porta da casa estiver aberta, nem entra, tá?", "All I want is the key. If the front door is open, don't even go in, okay?"))
falas("vila", ("Bom dia! Bora usar aquela chave? É o terceiro trabalho, mais 1.500.", "Morning! Ready to use that key? Third job, another 1,500."), ("Ela abre a igreja da vila velha. Já botei a vila no seu mapa.", "It opens the church in the old village. I already put the village on your map."),
      ("Não mora ninguém lá desde 1991. Sumiu todo mundo na mesma noite e ficou tudo pra trás. Estranho, né?", "Nobody's lived there since 1991. Everyone vanished on the same night and left everything behind. Weird, huh?"),
      ("Tem metade de um medalhão enterrada por lá. É isso que eu quero.", "Half of a medallion is buried somewhere around there. That's what I want."), ("Na igreja tem um livro que diz onde ela tá. Lê só essa parte. O resto é bobagem.", "There's a book in the church that says where it is. Just read that part. The rest is nonsense."))
falas("livro", ("14 de junho de 1991. A gente é em sete famílias. Acendemos uma vela pra cada uma.", "June 14, 1991. There are seven families of us. We lit one candle for each."),
      ("O que mora no fundo da lagoa é mais velho que a mata. Ele só dorme se o medalhão estiver inteiro, dentro do poço.", "What lives at the bottom of the pond is older than the woods. It only sleeps while the medallion is whole, inside the pit."),
      ("O Miller tirou o medalhão da água, e ele quebrou em dois. Naquela noite a lagoa subiu até a porta da igreja.", "Miller took the medallion out of the water, and it broke in two. That night the pond rose all the way to the church door."),
      ("A gente enterrou uma metade no cemitério. Ali ele nunca vai procurar: uma das pedras tem o nome dele.", "We buried one half in the graveyard. He'll never look there: one of the stones has his name on it."),
      ("A outra metade caiu no fundo da lagoa. Quem foi buscar não voltou.", "The other half sank to the bottom of the pond. The ones who went after it never came back."),
      ("Se você tá lendo isso, junta as duas e devolve pro poço. Por favor. Não entrega pra ele.", "If you're reading this, put the two together and give them back to the pit. Please. Don't hand them to him."))
falas("pagou", ("É ela. Nossa... depois de tanto tempo, é ela mesmo.", "That's it. Wow... after all this time, that's really it."), ("Fica com ela por enquanto. Os seus 1.500 já caíram.", "Hang on to it for now. Your 1,500 already went through."),
      ("Deu pra ouvir o sino daqui. E o vidro também. Você leu o livro todo, não leu?", "I could hear the bell from here. The glass, too. You read the whole book, didn't you?"), ("Tudo bem. Volta e dorme. Amanhã você entra na água.", "It's fine. Go back and get some sleep. Tomorrow you go in the water."))
falas("escolha", ("Oi. Agora dá pra me ouvir direito. É porque o medalhão tá inteiro.", "Hi. You can hear me properly now. It's because the medallion is whole."), ("Sabe o relógio que você achou lá no fundo? Era meu. Eu desci e não voltei.", "You know that watch you found down there? It was mine. I went down and never came back up."),
      ("O Miller não envelhece enquanto aquela coisa tá acordada. Por isso ele quer o medalhão longe da água.", "Miller doesn't age while that thing is awake. That's why he wants the medallion away from the water."),
      ("Se você entregar, ele paga uma fortuna. Mas ninguém nunca voltou pra casa pra gastar.", "If you hand it over, he pays a fortune. But nobody ever made it home to spend it."), ("Se você jogar no poço, a coisa volta a dormir. Pode ser o da vila ou o da lagoa, é tudo o mesmo.", "If you throw it in the pit, that thing goes back to sleep. The village well or the pond, it's all the same one."), ("E eu também vou poder dormir.", "And I'll finally get to sleep too."))
falas("lagoa", ("Bom dia! Hoje é o último. Mais 1.500 e você fecha os seis mil.", "Morning! Last one today. Another 1,500 and that makes your six thousand."), ("A outra metade tá no fundo da lagoa. Só que esse seu detector aí não funciona na água.", "The other half is at the bottom of the pond. Thing is, that detector of yours doesn't work in water."),
      ("Compra o de água na loja do celular, é baratinho. A caixa chega na varanda.", "Buy the water one in your phone's shop, it's cheap. The box shows up on the porch."), ("Na ponta do píer tem um cilindro de ar. Era de quem tentou antes de você.", "There's an air tank at the end of the pier. It belonged to the last person who tried."),
      ("Quando ele apitar bem rápido, é ali. Cava ligeiro e sobe. Não fica olhando em volta.", "When it beeps really fast, that's the spot. Dig quick and come up. Don't go looking around."))
falas("chegou_vila", ("Nossa, que lugar velho. Parece que faz muito tempo que não vem ninguém aqui.", "Wow, this place is old. Looks like nobody's been here in ages."))
for n, pt, en, fpt, fen in (("familias", "Moradores da vila, 1990", "Village residents, 1990", "São as famílias da vila. Pera, tem alguém atrás deles, do lado da casa.", "It's the families from the village. Wait, there's someone behind them, next to the house."),
                            ("criancas", "Crianças da vila, 1991", "Village children, 1991", "Três crianças na trilha. Elas nem viram quem tá lá atrás.", "Three kids on the trail. They didn't even notice who's back there."),
                            ("casal", "Casal da vila, 1988", "Village couple, 1988", "Um casal na frente de casa. Sumiram junto com os outros, coitados.", "A couple in front of their house. They vanished with everyone else, poor things."),
                            ("dono", "O morador da casa sozinha, 1989", "The man of the lone house, 1989", "Deve ser o cara que morava aqui. Sozinho, no meio do nada.", "This must be the guy who lived here. All alone, in the middle of nowhere."),
                            ("dono_noite", "O morador da casa sozinha, 1991", "The man of the lone house, 1991", "É ele de novo, de noite. Mas ele não morava sozinho? Quem é aquele na varanda?", "It's him again, at night. But didn't he live alone? Who's that on the porch?")):
    falas("foto_" + n, (fpt, fen))
    t("lastsignal.celular.foto_" + n, pt, en)
    t("item.lastsignal.foto_" + n, pt, en)
    t("block.lastsignal.foto_" + n, "Porta-retrato", "Picture frame")
falas("trancada", ("Trancada, claro.", "Locked, of course."))
falas("velas", ("As velas... elas acenderam sozinhas?", "The candles... did they just light themselves?"))
falas("fivela", ("Uma fivela de cinto. Não é isso.", "A belt buckle. Nope, not it."))
falas("colher", ("Uma colher? Quem é que enterra uma colher no cemitério?", "A spoon? Who buries a spoon in a graveyard?"))
falas("sino", ("O sino? Pera, quem tá tocando esse sino?", "The bell? Wait, who's ringing that bell?"))
falas("chegou_lagoa", ("Que silêncio. Não tem vento, não tem bicho... nem a água se mexe.", "It's so quiet. No wind, no animals... not even the water moves."))
falas("anzol", ("Ah, só um anzol velho.", "Oh, just an old fishhook."))
falas("relogio", ("Um relógio. Parou às 22:47... a mesma hora daquela ligação.", "A watch. It stopped at 22:47... the same time as that call."))
falas("buraco", ("Tenho que sair daqui. Agora, agora!", "I have to get out of here. Now, now!"))
falas("juntas", ("Elas grudaram sozinhas! Pera... o fundo tá se mexendo.", "They snapped together on their own! Wait... the bottom is moving."))
falas("voltou", ("Eu larguei isso! Como é que voltou pro meu bolso?", "I dropped this! How is it back in my pocket?"))
falas("chegou_casa", ("É aqui. Ih, a porta tá aberta.", "This is it. Uh-oh, the door is open."))
falas("chave", ("Achei a chave! Pera, a porta da casa... quem fechou?", "Found the key! Wait, the front door... who closed it?"))
falas("chave_abriu", ("Achei a chave! Pera, a porta da casa... quem abriu?", "Found the key! Wait, the front door... who opened it?"))
falas("de_novo", ("Apitou de novo. Ele falou pra eu voltar... ah, só mais uma vez. Vai que vale um extra pro Pipoca.", "It beeped again. He told me to go back... ah, just one more. Maybe it's worth something extra for Pipoca."))
falas("sucata", ("Só sucata. Deve estar aqui por perto.", "Just junk. It's got to be around here somewhere."))
falas("sucata_2", ("Mais sucata. Cadê essa chave?", "More junk. Where is that key?"))
falas("estalo", ("Oi? Tem alguém aí?", "Hello? Is someone there?"))
falas("foto", ("Uma foto de 1991. Olha, é a cabana... e quem é aquele ali atrás?", "A photo from 1991. Look, it's the cabin... and who's that in the back?"))
falas("atende_antes", ("Melhor atender o celular primeiro.", "I should get the phone first."))

# ------------------------------------------------------------ o que tem dentro do celular (quando cada coisa chega: Conteudo.java)
def c(chave, pt, en): t("lastsignal.celular." + chave, pt, en)


for k, pt, en in (("nova", "Nova mensagem: %s", "New message: %s"), ("nome.m", "Sr. Miller", "Mr. Miller"), ("nome.mae", "Mãe", "Mom"), ("nome.d", "Número desconhecido", "Unknown number"), ("nome.email", "e-mail", "e-mail"),
                  ("data", "Quarta-feira, 14 de junho", "Wednesday, June 14"), ("data2", "Quinta-feira, 15 de junho", "Thursday, June 15"), ("data3", "Sexta-feira, 16 de junho", "Friday, June 16"), ("data4", "Sábado, 17 de junho", "Saturday, June 17"), ("app.mapa", "Mapa", "Map"), ("app.loja", "Compras", "Shop"), ("compra", "Compra", "Purchase"), ("loja.0", "Detector de sinais estranhos", "Strange signal detector"), ("loja.1", "Detector de água", "Water detector"),
                  ("loja.0.texto", "Não acha metal. Ele apita quando tem alguém escondido por perto e aponta pra onde.", "Doesn't find metal. It beeps when someone's hiding nearby and points right at them."), ("loja.1.texto", "Acha metal no fundo da água. Vai servir para a lagoa.", "Finds metal under the water. You will need it for the pond."),
                  ("loja.breve", "Em breve", "Coming soon"), ("loja.indisponivel", "Ainda não está à venda", "Not for sale yet"), ("loja.comprar", "Comprar", "Buy"), ("loja.comprado", "Você já tem", "You already have it"), ("loja.caminho", "Comprado. Está a caminho", "Purchased. On its way"), ("loja.varanda", "A caixa está na varanda", "The box is on the porch"),
                  ("loja.falta", "Faltam R$ %s", "You need R$ %s more"), ("loja.chegou", "Compras: a sua caixa chegou na varanda", "Shop: your box is on the porch"), ("mapa.cabana", "Cabana", "Cabin"), ("mapa.campo", "Campo", "Field"), ("mapa.casa", "Casa sozinha", "Lone house"), ("mapa.vila", "Vila velha", "Old village"), ("mapa.lagoa", "Lagoa", "Pond"), ("mapa.estrada", "Seu carro", "Your car"),
                  ("mapa.voce", "Voltar para você", "Back to you"), ("mapa.canto", "Anexar ao canto da tela", "Pin to screen corner"), ("mapa.tirar", "Remover anexo do canto da tela", "Unpin from screen corner"), ("mapa.falta", "%s m", "%s m"), ("mapa.nada", "Nenhum destino agora", "No destination right now"), ("notas.titulo2", "Segundo contrato", "Second contract"), ("notas.b0", "Falar com o Sr. Miller", "Talk to Mr. Miller"), ("notas.b1", "Ir até a casa sozinha", "Go to the lone house"), ("notas.b2", "Achar a chave no quintal", "Find the key in the yard"),
                  ("notas.titulo3", "Terceiro contrato", "Third contract"), ("notas.c0", "Falar com o Sr. Miller", "Talk to Mr. Miller"), ("notas.c1", "Ir até a vila velha", "Go to the old village"), ("notas.c2", "Ler o livro da igreja", "Read the church book"), ("notas.c3", "Achar a metade do medalhão", "Find half of the medallion"),
                  ("notas.titulo4", "Último contrato", "Last contract"), ("notas.d0", "Falar com o Sr. Miller", "Talk to Mr. Miller"), ("notas.d1", "Comprar o detector de água", "Buy the water detector"), ("notas.d2", "Pegar o cilindro no píer", "Take the tank at the pier"), ("notas.d3", "Achar a outra metade", "Find the other half"),
                  ("app.telefone", "Telefone", "Phone"), ("app.mensagens", "Mensagens", "Messages"), ("app.email", "E-mail", "Mail"), ("app.fotos", "Fotos", "Photos"),
                  ("app.banco", "Banco", "Bank"), ("app.notas", "Notas", "Notes"), ("eu", "Você:", "You:"), ("imagem", "Foto", "Photo"), ("escrever", "Mensagem", "Message"),
                  ("feita", "Ligação feita", "Outgoing"), ("recebida", "Ligação recebida", "Incoming"), ("ligando", "Ligando para você", "Calling you"), ("chamando", "Chamando...", "Calling..."), ("atender", "Atender", "Answer"), ("recusar", "Recusar", "Decline"),
                  ("desligar", "Desligar", "Hang up"), ("falhou.m", "Ninguém fala nada. Mas dá pra ouvir alguém respirando.", "Nobody says a thing. But you can hear someone breathing."), ("falhou.mae", "Sem sinal. Tente mais tarde.", "No signal. Try again later."),
                  ("falhou.d", "Este número não existe.", "This number does not exist."), ("saldo", "Saldo", "Balance"), ("creditos", "reais", "reais"), ("extrato", "Extrato", "Activity"), ("meta", "Cirurgia do Pipoca", "Pipoca's surgery"), ("sem_extrato", "Nenhum lançamento.", "Nothing yet."),
                  ("deposito", "Depósito recebido", "Deposit received"), ("deposito_de", "Miller Propriedades", "Miller Properties"), ("foto_cabana", "Cabana. Enviada por Sr. Miller", "Cabin. Sent by Mr. Miller"), ("foto_trilha", "Trilha. Enviada por Sr. Miller", "Trail. Sent by Mr. Miller"),
                  ("foto_pipoca", "Pipoca. Enviada por Mãe", "Pipoca. Sent by Mom"), ("foto_1991", "Foto achada no campo, 1991", "Photo found in the field, 1991"), ("foto_noite", "Hoje, 22:59", "Today, 22:59"), ("notas.titulo", "Primeiro contrato", "First contract"), ("notas.0", "Falar com o Sr. Miller", "Talk to Mr. Miller"),
                  ("notas.1", "Pegar a pá e a lanterna", "Take the shovel and the flashlight"), ("notas.2", "Achar as moedas (%s de 5)", "Find the coins (%s of 5)"), ("notas.3", "Voltar para a cabana", "Go back to the cabin"), ("notas.4", "Entregar as moedas", "Deliver the coins"),
                  ("notas.detector", "Como usar o detector", "How to use the detector"), ("notas.como", "A seta aponta para o metal.\nBipe rápido: está quase embaixo.\nCave três vezes no mesmo lugar.", "The arrow points to the metal.\nFast beep: it is almost under you.\nDig three times in the same spot.")):
    c(k, pt, en)
for n, pt, en in ((0, "Já chegou? Vai devagar nessa estrada, hein.", "Are you there yet? Take it slow on that road, okay?"), (1, "O Pipoca comeu um pouquinho hoje. Ele fica olhando pra porta, te esperando.", "Pipoca ate a little today. He keeps staring at the door, waiting for you."), (2, "Cheguei, mãe! O sinal aqui é péssimo, mas tá tudo bem. Dá um beijo no Pipoca por mim.", "I'm here, Mom! The signal's terrible, but I'm okay. Give Pipoca a kiss for me."),
                  (3, "Oi, boa tarde! Aqui é o Miller. Vi que você já entrou na cabana.", "Hi, good afternoon! It's Miller. I see you're already in the cabin."), (4, "Fica à vontade, a casa é sua até acabar o trabalho. Só tranca a porta de noite. Já te ligo.", "Make yourself at home until the job's done. Just lock the door at night. I'll call you in a sec."),
                  (5, "Resumindo: cinco moedas antigas, lá no campo, no fim da trilha. A pá e a lanterna tão na caixa do lado da porta.", "So, to sum up: five old coins, out in the field at the end of the trail. Shovel and flashlight are in the crate by the door."), (6, "E volta antes de escurecer!", "And be back before dark!"), (7, "Beleza, combinado.", "Sounds good, deal."),
                  (8, "Para de cavar. Tem alguém te olhando da beira da mata.", "Stop digging. Someone's watching you from the edge of the woods."), (9, "Três moedas já! Você é bem mais rápido que os outros.", "Three coins already! You're way faster than the others."), (10, "O Miller já sabe que você achou a quarta. Ele sempre sabe.", "Miller already knows you found the fourth one. He always knows."),
                  (11, "Se o detector apitar de novo, não cava, tá? Só volta pra cabana.", "If the detector beeps again, don't dig, okay? Just go back to the cabin."), (12, "Volta sem correr. O homem da mata vai atrás de quem corre.", "Walk back, don't run. The man in the woods goes after people who run."), (13, "Você me ligou agora? Atendi e só ouvi água.", "Did you just call me? I picked up and all I heard was water."),
                  (14, "As moedas vão na caixa de ferro da varanda, tá?", "The coins go in the iron box on the porch, okay?"), (15, "Peguei as moedas! Os 1.500 já caíram. O Pipoca vai ficar feliz. Dorme bem, amanhã cedo eu ligo.", "Got the coins! The 1,500 went through. Pipoca will be happy. Sleep well, I'll call you early tomorrow."), (16, "Que foto linda da cabana! Mas quem é esse atrás de você?", "What a lovely photo of the cabin! But who's that behind you?"), (56, "Olha quem mandou oi! Ele tá aqui na cozinha comigo.", "Look who says hi! He's here in the kitchen with me."), (18, "Tirei agora, da sua janela. Boa noite.", "Just took it, from your window. Good night."),
                  (19, "Bom dia! Tem trabalho novo hoje. Vou te ligar.", "Morning! New job today. I'm going to call you."), (20, "A casa tá no seu mapa. Segue a linha azul e procura a chave no quintal.", "The house is on your map. Follow the blue line and look for the key in the yard."), (21, "Beleza, tô indo.", "Okay, on my way."),
                  (22, "Bom dia! Dormiu bem? O Pipoca abanou o rabo hoje quando eu falei o seu nome.", "Good morning! Did you sleep well? Pipoca wagged his tail today when I said your name."), (23, "Eu dormi nessa casa uma vez. Não entra nela.", "I slept in that house once. Don't go in."), (24, "É essa mesmo! Mais 1.500 na sua conta. Guarda a chave e não dá pra ninguém.", "That's the one! Another 1,500 in your account. Keep the key and don't give it to anyone."),
                  (25, "Ela abre uma porta lá na vila velha. Na hora certa eu te falo.", "It opens a door in the old village. I'll tell you when it's time."), (26, "Não foi o vento que mexeu naquela porta.", "It wasn't the wind that moved that door."),
                  (27, "Bom dia! Hoje a gente usa a chave. Atende aí.", "Morning! Today we use the key. Pick up."), (28, "Sonhei com você essa noite. Você tava dentro da água e não subia. Me liga, por favor.", "I dreamed about you last night. You were under the water and didn't come up. Call me, please."),
                  (29, "A igreja é aquela de pedra, no fim da rua. Não tem erro.", "The church is the stone one, at the end of the street. You can't miss it."), (30, "Eu nasci nessa vila. A minha casa era a primeira, do lado do poço.", "I was born in that village. Mine was the first house, next to the well."), (31, "Agora você leu. Agora você sabe o que ele quer.", "Now you've read it. Now you know what he wants."),
                  (40, "Dorme bem. E tranca a porta, hein.", "Sleep well. And lock that door, okay?"), (41, "Como é o nome do seu patrão mesmo? Miller? O seu avô Antônio foi trabalhar pra um Miller em 1964 e nunca mais voltou.", "What's your boss's name again? Miller? Your grandpa Antônio went to work for a Miller in 1964 and never came back."),
                  (42, "Bom dia! Último trabalho. Atende aí.", "Morning! Last job. Pick up."), (43, "O detector de água tá em Compras. Dinheiro você já tem, né?", "The water detector is in Shop. You've got the money now, right?"), (44, "O veterinário ligou. Se pagar até segunda, ele opera o Pipoca. Você volta amanhã, né?", "The vet called. If we pay by Monday, he'll operate on Pipoca. You're coming back tomorrow, right?"),
                  (45, "Quando estiver na água, não olha pra dentro do poço.", "When you're in the water, don't look into the pit."), (46, "Você conseguiu! Os 1.500 já caíram. Agora traz o medalhão pra caixa de ferro da varanda e eu te pago mais 100 mil reais.", "You did it! The 1,500 went through. Now bring the medallion to the iron box on the porch and I'll pay you another 100,000 reais."), (47, "E não dá ouvido pro que falam no telefone. Pensa no seu cachorro.", "And don't listen to what they tell you on the phone. Think about your dog."),
                  (48, "Valeu! Seu trabalho acabou. O próximo chega na quarta. Pode deixar o celular na mesa. Do carro você também não vai precisar.", "Thanks! Your job is done. The next one gets here on Wednesday. Just leave the phone on the table. You won't need the car either."), (49, "O Pipoca não para de latir pra porta. E tem um barulho de água embaixo da casa.", "Pipoca won't stop barking at the door. And there's a sound of water under the house."), (50, "Obrigado. Agora eu posso desligar.", "Thank you. I can hang up now."), (51, "Poxa. Você não devia ter feito isso.", "Oh, come on. You really shouldn't have done that."), (52, "Era só me entregar o medalhão. Só isso.", "All you had to do was give me the medallion. That's it."),
                  (53, "Agora eu quero ver você chegar no seu carro.", "Now let's see you make it to your car."), (54, "Você já foi? O Pipoca tá rosnando pro quintal. Tem uma pessoa muito alta parada onde tava o seu carro. Ela não se mexe.", "Did you leave already? Pipoca is growling at the yard. There's a very tall person standing where your car was. It's not moving."),
                  # 100 + n: o que quem joga responde sozinho a mensagem n
                  (104, "Viu como? Bom, pode ligar.", "Saw how? Well, go ahead and call."), (109, "Que outros?", "What others?"), (111, "Ué, por quê? O que tem lá?", "Huh, why? What's out there?"), (114, "Tá bom, deixo lá.", "Got it, I'll leave them there."), (115, "Pera. Como é que você sabe o nome do meu cachorro?", "Wait. How do you know my dog's name?"), (119, "Bom dia. Pode ligar.", "Morning. Go ahead."), (125, "Que porta? O que tem lá dentro?", "What door? What's in there?"), (127, "Tá, vou atender.", "Okay, picking up."), (129, "Certo, tô a caminho.", "Okay, on my way."), (140, "Já tranquei. Quem é que anda aqui fora de noite?", "Already did. Who's walking around out here at night?"), (142, "Tá. Depois desse eu vou embora.", "Okay. After this one I'm leaving."), (143, "Tenho. Vou comprar agora.", "I do. Buying it now."), (147, "Então você sabe quem me ligou.", "So you know who called me."), (148, "Como assim? Eu tenho que voltar pra casa. O Pipoca tá me esperando.", "What do you mean? I have to go home. Pipoca is waiting for me."), (153, "Acabou, Miller. Não trabalho mais pra você.", "It's over, Miller. I don't work for you anymore."), (113, "Eu não, mãe. O celular tava no bolso.", "Not me, Mom. The phone was in my pocket."), (116, "Que foto, mãe? Eu não mandei nada.", "What photo, Mom? I didn't send anything."), (122, "Ai, que saudade dele. Dormi mal, mas tô bem. Já tenho 1.500, mãe!", "Aw, I miss him so much. Slept badly, but I'm okay. I've got 1,500 already, Mom!"), (128, "Foi só um sonho, mãe. Falta pouco pra cirurgia. E o Pipoca, como tá?", "It was just a dream, Mom. We're almost there with the surgery. How's Pipoca?"), (141, "O vô Antônio? Mãe, você nunca me contou isso!", "Grandpa Antônio? Mom, you never told me that!"), (144, "Volto sim! Falta só um trabalho. Fala pro Pipoca aguentar firme.", "I am! Just one more job. Tell Pipoca to hang in there."), (149, "Não abre a porta pra ninguém, mãe!", "Don't open the door for anyone, Mom!"), (154, "Tranca tudo e fica com o Pipoca, mãe. Tô voltando!", "Lock everything and stay with Pipoca, Mom. I'm coming back!"), ):
    c(f"msg.{n}", pt, en)
# do mais velho para o mais novo: cada um diz quem escreve, por que escreve e o que aconteceu
for n, de, das, pt, en in (
        (34, ("Miller Propriedades", "Miller Properties"), ("O trabalho é seu", "The job is yours"),
         "Oi,\nVimos a sua resposta no anúncio e o trabalho é seu!\nO Sr. Miller comprou um terreno grande no meio da mata e quer alguém com detector de metais pra achar o que as pessoas perderam lá.\nSão quatro trabalhos, e cada um paga 1.500 reais. No total, 6.000.\nVocê dorme na cabana do terreno. Assim que entrar nela, o Sr. Miller te chama.\nE melhoras pro cachorrinho!\nMiller Propriedades",
         "Hi,\nWe saw your reply to our ad, and the job is yours!\nMr. Miller bought a big piece of land out in the woods and needs someone with a metal detector to find what people lost there.\nThere are four jobs, and each one pays 1,500 reais. That's 6,000 in total.\nYou'll sleep in the cabin on the land. As soon as you walk in, Mr. Miller will get in touch.\nAnd we hope the little dog gets better!\nMiller Properties"),
        (32, ("Miller Propriedades", "Miller Properties"), ("Contrato: como funciona", "Contract: how it works"),
         "Oi,\nFunciona assim:\n1. Ache as coisas com o detector e desenterre com a pá.\n2. Tudo o que você achar é do Sr. Miller.\n3. Cada trabalho terminado vale 1.500 reais, e o dinheiro cai na hora.\n4. Volte pra cabana antes de escurecer.\n5. Não mora ninguém nessa mata. Se você vir alguém, não chegue perto.\nQualquer coisa, é só chamar.\nMiller Propriedades",
         "Hi,\nHere's how it works:\n1. Find things with the detector and dig them up with the shovel.\n2. Everything you find belongs to Mr. Miller.\n3. Each finished job pays 1,500 reais, and you get the money right away.\n4. Get back to the cabin before dark.\n5. Nobody lives in these woods. If you see someone, don't go near them.\nIf you need anything, just ask.\nMiller Properties"),
        (33, ("Miller Propriedades", "Miller Properties"), ("Como chegar na cabana", "How to get to the cabin"),
         "Oi,\nVenha com o seu carro e traga o seu detector de metais. A porteira é de madeira, na beira da estrada. Entre e pare logo à esquerda. Dali em diante é a pé, porque o carro não passa na trilha.\nA cabana já tá marcada no mapa do seu celular.\nMandamos duas fotos pra você não se perder: a cabana onde você vai dormir e a trilha que vai dela até o campo das moedas.\nBoa viagem!\nMiller Propriedades",
         "Hi,\nCome in your own car and bring your metal detector. It's a wooden gate, right by the road. Drive in and park on the left. From there you walk, because the car won't fit on the trail.\nThe cabin is already marked on your phone's map.\nHere are two photos so you don't get lost: the cabin where you'll sleep, and the trail from there to the field with the coins.\nHave a safe trip!\nMiller Properties"),
        (35, ("Cartório de Registro", "Land Registry"), ("Resposta: quem é o dono do terreno?", "Reply: who owns the land?"),
         "Boa noite,\nHoje cedo você perguntou aqui se o Sr. Miller comprou mesmo esse terreno no mês passado.\nNão comprou, não. O terreno é dele desde 1912.\nA gente achou estranho e foi olhar todos os papéis. É o mesmo nome e a mesma assinatura, de 1912 até hoje. Ninguém vive tanto tempo assim.\nOlha, se você ainda não aceitou o trabalho, não aceita.",
         "Good evening,\nThis morning you asked us if Mr. Miller really bought that land last month.\nHe didn't. It's been his since 1912.\nWe thought that was odd, so we went through all the paperwork. Same name, same signature, from 1912 until today. Nobody lives that long.\nLook, if you haven't taken the job yet, don't."),
        (36, ("Alguém da foto", "Someone in the photo"), ("Sobre a foto que você desenterrou", "About the photo you dug up"),
         "Oi. Você desenterrou uma foto no campo hoje. Eu tô nela.\nFoi tirada em 14 de junho de 1991. A minha família trabalhava pro Miller, igual a você, e morava nessa mesma cabana.\nA gente era em sete. Agora conta as pessoas da foto: são oito.\nOlha pra direita, atrás da árvore. Ninguém ali conhecia aquele homem.\nEle ainda tá aí.",
         "Hi. You dug up a photo in the field today. I'm in it.\nIt was taken on June 14, 1991. My family worked for Miller, just like you, and lived in that same cabin.\nThere were seven of us. Now count the people in the photo: there are eight.\nLook to the right, behind the tree. None of us knew that man.\nHe's still there."),
        (37, ("Banco", "Bank"), ("Você recebeu R$ 1.500", "You received R$ 1,500"),
         "Oi!\nMiller Propriedades depositou R$ 1.500 na sua conta.\nMotivo: cinco moedas antigas, primeiro trabalho.\nO dinheiro já tá liberado pra usar.\nSua meta \"Cirurgia do Pipoca\": R$ 1.500 de R$ 5.500.",
         "Hi!\nMiller Properties deposited R$ 1,500 into your account.\nReason: five old coins, first job.\nThe money is ready to use.\nYour goal \"Pipoca's surgery\": R$ 1,500 of R$ 5,500."),
        (38, ("Jornal da Região", "Regional Newspaper"), ("Resposta: a vila que ficou vazia", "Reply: the village that was left empty"),
         "Bom dia!\nVocê perguntou pra gente sobre a vila velha.\nEm 15 de junho de 1991, um entregador chegou lá e não achou ninguém. Eram sete famílias. As portas tavam abertas e as camas, arrumadas.\nO mais esquisito: as portas tavam molhadas até a altura do joelho, e não tinha chovido.\nO dono do terreno, um tal de Miller, não quis falar com a gente.\nSe descobrir alguma coisa, conta pra nós!\nJornal da Região",
         "Good morning!\nYou asked us about the old village.\nOn June 15, 1991, a delivery man got there and found no one. There were seven families. The doors were open and the beds were made.\nThe weirdest part: the doors were wet up to knee height, and it hadn't rained.\nThe owner of the land, some guy named Miller, wouldn't talk to us.\nIf you find anything out, let us know!\nRegional Newspaper"),
        (39, ("Miller Propriedades", "Miller Properties"), ("Lista de contratados", "List of hired workers"),
         "(Este e-mail foi enviado para você por engano.)\n1912: Augusto Ferraz. Não voltou da lagoa.\n1938: Helena Prado. Não voltou da lagoa.\n1964: Antônio Duarte. Não voltou da lagoa.\n1991: famílias Alves, Moura, Lopes, Teles, Rocha, Pires e Nunes. Nenhuma voltou.\nEste ano: chegou na quarta-feira, no próprio carro. Cava rápido. Leu o livro. Precisa do dinheiro para o cachorro: não vai desistir.\nProcurar o próximo.",
         "(This e-mail was sent to you by mistake.)\n1912: Augusto Ferraz. Did not come back from the pond.\n1938: Helena Prado. Did not come back from the pond.\n1964: Antônio Duarte. Did not come back from the pond.\n1991: the Alves, Moura, Lopes, Teles, Rocha, Pires and Nunes families. None came back.\nThis year: arrived on Wednesday, in their own car. Digs fast. Read the book. Needs the money for the dog: won't quit.\nLook for the next one.")):
    for k, v in (("de", de), ("assunto", das), ("texto", (pt, en))):
        c(f"email.{n}.{k}", *v)

d = RES / "assets/lastsignal/lang"
d.mkdir(parents=True, exist_ok=True)
for n, pt, en in (("toque", "Celular toca", "Cell phone rings"), ("celular", "Celular vibra", "Cell phone buzzes"), ("mensagem", "Chega uma mensagem", "Message arrives"), ("batidas", "Batem na porta", "Knocking on the door"), ("galho", "Galho quebra", "Branch snaps")):
    t("subtitles.lastsignal." + n, pt, en)
for i, l in enumerate(("pt_br", "en_us")):
    (d / f"{l}.json").write_text(json.dumps({k: v[i] for k, v in T.items()}, ensure_ascii=False, indent=1), encoding="utf-8")


def dado(c, o):
    p = RES / "data" / c
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(o, indent=1), encoding="utf-8")


dado("lastsignal/dimension_type/mata.json", {"ambient_light": 0.035, "bed_works": True, "coordinate_scale": 1.0, "effects": "lastsignal:mata", "has_ceiling": False, "has_raids": False, "has_skylight": True, "height": 256,
     "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0, "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "natural": True, "piglin_safe": False, "respawn_anchor_works": False, "ultrawarm": False})
dado("lastsignal/worldgen/biome/mata.json", {"has_precipitation": True, "temperature": 0.5, "downfall": 0.8, "effects": {"sky_color": 0x7F888C, "fog_color": 0x7F888C, "water_color": 0x2B3A3A, "water_fog_color": 0x0A1212,
     "grass_color": 0x5F6440, "foliage_color": 0x3C4A30}, "carvers": {}, "features": [], "spawn_costs": {}, "spawners": {}})
dado("lastsignal/worldgen/world_preset/mata.json", {"dimensions": {"minecraft:overworld": {"type": "lastsignal:mata", "generator": {"type": "lastsignal:mata", "biome_source": {"type": "minecraft:fixed", "biome": "lastsignal:mata"}}}}})
dado("minecraft/tags/worldgen/world_preset/normal.json", {"values": ["lastsignal:mata"]})
dado("minecraft/tags/block/dirt.json", {"values": ["lastsignal:terra_remexida"]})
print(len(T), "textos")

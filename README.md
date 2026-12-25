# Lost Guilds
<img width="256" height="256" alt="Ícone do plugin: Lost Guilds" src="https://github.com/user-attachments/assets/5f7a0c06-886b-41b1-9699-9a60726c43f5" />

Plugin de guildas para Paper 1.21+ com suporte a Geyser e Floodgate.

O plugin exibe a tag colorida da guilda no chat, acima da cabeça do jogador e na lista do TAB. No celular (Bedrock), o comando `/g` abre menus nativos com botões e formulários. No PC (Java), abre um menu de baú clicável, além dos comandos no chat com Tab Complete.

## O que tem no plugin

- Criação e gerenciamento de guildas com nome, tag (2 a 5 caracteres), 12 opções de cor e cargos (Líder, Oficial e Membro).
- Bandeira da guilda: o líder segura qualquer bandeira feita no tear e salva ela como bandeira oficial da guilda.
- Baú da guilda (`/g chest`): inventário compartilhado de 27 slots salvo em SQLite, com travas contra duplicação.
- Base da guilda (`/g sethome` / `/g home`): o líder salva as coordenadas da base para os membros consultarem (apenas exibição de coordenadas, sem teleporte).
- Área protegida da base (Safe Area): protege um raio configurável ao redor da base (padrão de 100 blocos horizontais) contra quebra/colocação de blocos, fogo, baldes, explosões e acesso a baús/containers por não-membros, além de impedir bases sobrepostas.
- Baú de recuperação ao morrer: se a guilda tiver uma base definida, os itens do jogador (inventário, hotbar, armadura e offhand) são guardados automaticamente em um baú duplo (54 slots) em um local livre próximo à base, com título na cor da guilda, acesso exclusivo do dono, proteção contra funis e bloqueio de farm de baús ao quebrar.
- Avisos globais na Boss Bar (`/aviso` / `/pararaviso`): administradores exibem comunicados globais para jogadores Java e Bedrock com códigos de cor `&`, com exibição automática para quem entrar durante o aviso.
- Diplomacia: pedidos de aliança entre guildas e marcação de guildas rivais.
- Chat privado da guilda (`/gc`) com opção de deixar ativado ou desativado.
- Integração opcional com PlaceholderAPI e salvamento automático em `plugins/LostGuilds/guilds.db`.

## Instalação

1. Compile o projeto:
   - Windows: `.\mvnw.cmd clean package`
   - Linux/macOS: `./mvnw clean package`
2. Coloque o arquivo `target/LostGuilds.jar` na pasta `plugins/` do servidor Paper.
3. Deixe o Geyser e o Floodgate instalados caso queira os menus nativos no Bedrock.
4. Inicie o servidor para gerar o `plugins/LostGuilds/config.yml` e o banco `guilds.db`.

Se você preferir formatar o chat ou o TAB com outro plugin (EssentialsChat, LPC, TAB), basta desativar a exibição nativa no `config.yml` e usar os placeholders abaixo.

## Comandos

| Comando | Função |
|---|---|
| `/g` (ou `/guild`, `/guilda`) | Abre o menu da guilda |
| `/g criar <TAG> <Nome>` | Cria uma nova guilda |
| `/g convidar <jogador>` | Convida um jogador online |
| `/g aceitar [tag]` / `/g recusar [tag]` | Aceita ou recusa um convite |
| `/g tag <nova>` / `/g cor <cor>` / `/g renomear <nome>` | Altera o visual da guilda (Líder) |
| `/g bandeira [definir\|pegar\|remover]` | Define a bandeira na mão, pega uma cópia ou remove |
| `/g chest` (ou `/g bau`) | Abre o baú compartilhado da guilda (27 slots) |
| `/g sethome` / `/g home` / `/g delhome` | Marca, exibe ou remove as coordenadas da base da guilda (sem teleporte) |
| `/g aliada <tag>` / `/g rival <tag>` / `/g neutra <tag>` | Gerencia guildas aliadas e rivais |
| `/g diplomacia` | Abre o menu de diplomacia |
| `/g promover` / `/g rebaixar` / `/g expulsar <membro>` | Gerencia cargos e membros |
| `/g transferir <membro>` | Passa a liderança para outro membro |
| `/g info [tag]` / `/g listar` | Mostra informações de uma guilda ou lista todas |
| `/g sair` / `/g desfazer` | Sai ou apaga a guilda |
| `/gc [mensagem]` | Envia mensagem no chat da guilda ou alterna o modo chat da guilda |
| `/g reload` | Recarrega o `config.yml` (permissão `lostguilds.admin`) |
| `/aviso <mensagem>` (ou `/bossbar`) | Exibe ou atualiza um aviso global na Boss Bar (permissão `lostguilds.admin`) |
| `/pararaviso` (ou `/avisooff`, `/hidebossbar`) | Remove o aviso global da Boss Bar (permissão `lostguilds.admin`) |

## Placeholders (PlaceholderAPI)

- `%lostguilds_tag%` (tag pura, ex: `LOST`)
- `%lostguilds_tag_formatted%` (tag formatada com cor e colchetes)
- `%lostguilds_name%` (nome da guilda)
- `%lostguilds_color%` (código de cor da guilda)
- `%lostguilds_role%` (cargo do jogador)
- `%lostguilds_members%` (quantidade de membros)
- `%lostguilds_allies%` (quantidade de guildas aliadas)
- `%lostguilds_rivals%` (quantidade de guildas rivais)
- `%lostguilds_home%` (coordenadas da base da guilda, se marcada)
- `%lostguilds_has_guild%` (`true` ou `false`)

## Permissões

- `lostguilds.use` — Permite usar o sistema de guildas (`default: true`)
- `lostguilds.create` — Permite criar uma guilda (`default: true`)
- `lostguilds.admin` — Permite recarregar configurações e administrar guildas (`default: op`)
- `lostguilds.bypass` — Ignora a proteção de área das bases de guildas (`default: op`)

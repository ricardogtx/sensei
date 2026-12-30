# 先生 sensei

**[English](#english) · [Português](#português)**

---

## English

**sensei** is a self-hosted study platform where [Claude Code](https://code.claude.com) is your teacher.
Lessons, exercises (multiple choice, fill in the blank, free text, command output), corrections, rewrites,
questions to the teacher, lesson history and progress (weak points, spaced-repetition vocabulary, a cheat
sheet of your recurring mistakes) all happen in your browser — on your own machine.

It uses the `claude` CLI you already have, with your own Claude subscription. There is no API key and no
server in the cloud.

> **Status:** early (v0.1). English is the first complete course; more courses (networking, Linux,
> programming languages, PostgreSQL) are planned.

### How it works

```
browser ──► sensei (Spring Boot, 127.0.0.1 only) ──► claude -p (stream-json)
               │  builds the prompt: teacher template + your progress (fenced as untrusted data)
               │  validates the answer against a JSON Schema, sanitises it, stores it
               └─► SQLite (default) or PostgreSQL
```

- Objective questions are graded locally, without the model.
- The teacher's text is rendered through an HTML sanitiser under a strict Content-Security-Policy.
- Two modes: **RESTRICTED** (default — the teacher has no tools at all) and **FULL** (the teacher gets file
  and shell tools behind an approval UI, a hard deny list and Claude Code's OS sandbox). See
  [SECURITY.md](SECURITY.md).

### Requirements

- Java 21
- [Claude Code](https://code.claude.com) installed and logged in (`claude` on your `PATH`)
- Optional: Docker (PostgreSQL, integration tests), `bubblewrap` + `socat` (sandbox for FULL mode)

### Quick start

```bash
git clone https://github.com/<you>/sensei.git && cd sensei
./mvnw spring-boot:run
```

Open <http://127.0.0.1:8080>. The access token is in `~/.sensei/access-token` (it is never printed).

Your data lives in `~/.sensei` (or `$SENSEI_DATA_DIR`) — **never inside the repository**; sensei refuses to
start if the data directory is inside a git working tree. Personal settings go in
`<data-dir>/sensei.properties` (see [docs/sensei.properties.example](docs/sensei.properties.example)).

### Customising the teacher

Generic teacher instructions live in `src/main/resources/teachers/`. To personalise one without touching
the repository, put your own version in `<data-dir>/teachers/<name>.md`.

### Courses from recorded classes

Studying a video course? Transcribe the videos locally (e.g. whisper.cpp), list them in a TSV index
and declare the course in `<data-dir>/sensei.properties`; each lesson then replaces one class (short
ones are merged) with a study guide, the code shown, `[mm:ss]` marks worth rewatching and exam-style
questions. With a deadline, the dashboard shows the daily pace needed to finish on time.

```properties
sensei.courses.mycourse.name=My video course
sensei.courses.mycourse.teacher=video-course-teacher
sensei.courses.mycourse.syllabus=/path/to/syllabus.tsv
sensei.courses.mycourse.deadline=2027-05-31
# optional: rewrites per question (default: no limit)
sensei.courses.mycourse.max-rewrites=2
# optional: lessons that review a weak point before it is parked as "practise in the IDE"
sensei.courses.mycourse.max-reviews=2
# optional: folder for the extra IDE exercises (see below)
sensei.courses.mycourse.practice-dir=/path/to/practice
```

**Practice in the IDE (optional).** With `practice-dir`, the course page offers small Maven exercises
(skeleton + ready JUnit tests) about the parked weak points and finished lessons. Open the folder in
your IDE, make the tests pass, and sensei reads the Maven test report; the teacher can also review
your solution. They never block the lessons. sensei writes the files but never compiles or runs them;
the teacher's sources pass a safety check first (one package, allow-listed imports, no file system,
network, processes or reflection), and the `pom.xml` is a fixed template.

Index lines: `key<TAB>group<TAB>title<TAB>minutes<TAB>transcript` (transcript `.srt` or text, relative to
the index directory and never outside it). Transcripts are sent to the teacher as untrusted data.
Code answers are typed without an IDE, so this teacher grades code on the concept (syntax slips are
listed but do not count) and favours reading code over writing it.

Spring Boot reads `.properties` files as ISO-8859-1: write accents as `\u00f3` (e.g. `P\u00f3s`).

### Development

```bash
./mvnw verify                      # unit + integration tests (PostgreSQL tests need Docker)
./scripts/install-git-hooks.sh     # gitleaks on every commit
```

Code, comments and commit messages are in English. Contributions are welcome — please read
[SECURITY.md](SECURITY.md) first.

### License

[GNU AGPL-3.0](LICENSE). If you run a modified version as a network service, you must offer its source code.

---

## Português

**sensei** é uma plataforma de estudos que roda na sua máquina, em que o [Claude Code](https://code.claude.com)
é o seu professor. Aulas, exercícios (múltipla escolha, lacunas, texto livre, saída de comando), correções,
reescritas, dúvidas, histórico e progresso (pontos fracos, vocabulário com repetição espaçada, folha de
consulta dos seus erros recorrentes) acontecem no navegador — no seu computador.

Usa o `claude` que você já tem, com a sua própria assinatura. Sem chave de API e sem servidor na nuvem.

> **Estado:** inicial (v0.1). Inglês é o primeiro curso completo; outros cursos (redes, Linux, linguagens de
> programação, PostgreSQL) estão planejados.

### Como funciona

```
navegador ──► sensei (Spring Boot, só 127.0.0.1) ──► claude -p (stream-json)
                │  monta o prompt: template do professor + seu progresso (marcado como dado não confiável)
                │  valida a resposta contra um JSON Schema, sanitiza e grava
                └─► SQLite (padrão) ou PostgreSQL
```

- Questões objetivas são corrigidas localmente, sem o modelo.
- O texto do professor passa por um sanitizador de HTML, sob uma Content-Security-Policy estrita.
- Dois modos: **RESTRICTED** (padrão — o professor não tem nenhuma ferramenta) e **FULL** (o professor tem
  ferramentas de arquivo e terminal, com aprovação por clique, lista de proibições e o sandbox do Claude
  Code). Veja o [SECURITY.md](SECURITY.md).

### Requisitos

- Java 21
- [Claude Code](https://code.claude.com) instalado e logado (`claude` no `PATH`)
- Opcional: Docker (PostgreSQL, testes de integração), `bubblewrap` + `socat` (sandbox do modo FULL)

### Começo rápido

```bash
git clone https://github.com/<voce>/sensei.git && cd sensei
./mvnw spring-boot:run
```

Abra <http://127.0.0.1:8080>. O token de acesso está em `~/.sensei/access-token` (ele nunca é impresso).

Seus dados ficam em `~/.sensei` (ou `$SENSEI_DATA_DIR`) — **nunca dentro do repositório**; o sensei se
recusa a iniciar se a pasta de dados estiver dentro de um repositório git. Configurações pessoais vão em
`<pasta-de-dados>/sensei.properties` (veja [docs/sensei.properties.example](docs/sensei.properties.example)).

### Personalizando o professor

As instruções genéricas ficam em `src/main/resources/teachers/`. Para personalizar sem mexer no repositório,
coloque a sua versão em `<pasta-de-dados>/teachers/<nome>.md`.

### Cursos a partir de videoaulas

Fazendo um curso em vídeo? Transcreva os vídeos localmente (por exemplo, com o whisper.cpp), liste-os
num índice TSV e declare o curso em `<data-dir>/sensei.properties`. Cada aula substitui uma videoaula
(as curtas são agrupadas) com guia de estudo, o código mostrado, marcas `[mm:ss]` que valem rever e
questões no estilo de prova. Com um prazo, o painel mostra o ritmo diário necessário.

```properties
sensei.courses.meucurso.name=Meu curso em vídeo
sensei.courses.meucurso.teacher=video-course-teacher
sensei.courses.meucurso.syllabus=/caminho/para/syllabus.tsv
sensei.courses.meucurso.deadline=2027-05-31
# opcional: reescritas por questão (padrão: sem limite)
sensei.courses.meucurso.max-rewrites=2
# opcional: aulas que revisam um ponto fraco antes de ele ir para "praticar na IDE"
sensei.courses.meucurso.max-reviews=2
# opcional: pasta dos exercícios extras na IDE (veja abaixo)
sensei.courses.meucurso.practice-dir=/caminho/para/pratica
```

**Prática na IDE (opcional).** Com `practice-dir`, a página do curso oferece exercícios Maven pequenos
(esqueleto + testes JUnit prontos) sobre os pontos fracos estacionados e as aulas terminadas. Abra a
pasta na IDE, faça os testes passarem e o sensei lê o relatório de testes do Maven; o professor também
pode revisar sua solução. Nunca travam as aulas. O sensei grava os arquivos, mas nunca os compila nem
executa; o código do professor passa antes por uma checagem de segurança (um pacote, imports permitidos,
sem sistema de arquivos, rede, processos ou reflexão), e o `pom.xml` é um modelo fixo.

Linhas do índice: `chave<TAB>grupo<TAB>título<TAB>minutos<TAB>transcrição` (`.srt` ou texto, relativo à
pasta do índice e nunca fora dela). As transcrições vão ao professor como dados não confiáveis.
As respostas de código são digitadas sem IDE, então esse professor corrige código pelo conceito (deslizes
de sintaxe são apontados, mas não contam) e prefere ler código a escrever.

O Spring Boot lê arquivos `.properties` como ISO-8859-1: escreva acentos como `\u00f3` (ex.: `P\u00f3s`).

### Desenvolvimento

```bash
./mvnw verify                      # testes unitários e de integração (os de PostgreSQL precisam de Docker)
./scripts/install-git-hooks.sh     # gitleaks em todo commit
```

Código, comentários e mensagens de commit são em inglês. Contribuições são bem-vindas — leia o
[SECURITY.md](SECURITY.md) antes.

### Licença

[GNU AGPL-3.0](LICENSE). Se você disponibilizar uma versão modificada como serviço de rede, precisa oferecer
o código-fonte dela.

# sTLA+

A port of the [TLA+ tools](https://github.com/tlaplus/tlaplus) from Java to [Blood](https://blood-lang.org/): one native program, no JVM.

The reference is tlaplus commit [`7c00e6c4f`](https://github.com/tlaplus/tlaplus/commit/7c00e6c4f31e587b17fdd8a9a619ddd150d2bd6e) (TLC 2026.12.16). The goal is the same behavior for every tool in `tla2tools.jar`, and for the proof manager [tlapm](https://github.com/tlaplus/tlapm) with the provers it comes with. **It is not finished:** see [what is missing](#what-is-missing).

## Use

Download `stla-linux-x86_64.tar.gz` from the [releases](https://github.com/vjeux/stlaplus/releases), unpack it, and run it. It is one file, and you do not need Java:

```
curl -LO https://github.com/vjeux/stlaplus/releases/latest/download/stla-linux-x86_64.tar.gz
tar xzf stla-linux-x86_64.tar.gz
./stla/stla tlc MySpec
```

Each [release](https://github.com/vjeux/stlaplus/releases) has a list of what changed, of its speed against TLC and the release before, and of all wrong results that we know of. `./stla --version` says which one you have.

It needs Linux on x86-64 with the GNU C library 2.34 or newer (Ubuntu 22.04, Debian 12, RHEL 9) and a processor with AVX2, which nearly all have since 2013. The program reserves 64 GB of addresses, not memory, so `ulimit -v` must not be lower.

```
./stla tlc MySpec          # model checker, same options as tlc2.TLC
./stla sany MySpec.tla     # parser
./stla pcal MySpec.tla     # PlusCal translator
./stla tla2tex MySpec.tla  # typesetter
./stla fmt MySpec.tla      # formatter
./stla xml MySpec.tla      # XML exporter
./stla repl
```

**In place of Java:** with a link to it that is called `java`, the program does what `java` does with the tools: `java -version`, `java -XX:+UseParallelGC -cp tla2tools.jar tlc2.TLC MySpec`, `java -jar tla2tools.jar MySpec`, `java -cp tla2tools.jar:CommunityModules-deps.jar tlc2.TLC MySpec`. So scripts that call Java work as they are. It runs its own tools then, not those in the jar, so another version of TLC in there makes no difference. The extension for VS Code finds it if `tlaplus.java.home` is a folder where `bin/java` is this link; the commands that it runs work, but we have not tried it inside of VS Code yet.

A class name works too: `./stla tlc2.TLC MySpec`. The options of `java` go before it, and mean the same: `-Xmx4g`, `-Xss16m`, `-Dname=value`, `-ea:tlc2...`, `-cp lib/*`, `-jar FILE`, `@FILE`, the variables `JDK_JAVA_OPTIONS`, `JAVA_TOOL_OPTIONS` and `CLASSPATH`, and so on. Options that only tune Java's machine, such as `-XX:+UseParallelGC`, are read and checked, but do nothing.

**To build it yourself,** you need Clang 23, LLD, Blood 0.0.22, and the packages with the headers of the C library and GCC's files for the linker (`glibc-devel` and `gcc`, or `libc6-dev` and `gcc`). It takes about 40 GB of memory and seven minutes on eight cores:

```
blood build --lto=thin --pgo use=stla.profdata -o stla
```

A program that shall run on another machine with an older system needs `BLOOD_NO_RELR=1` in front of that.

`stla.profdata` says how often each part of the program runs, so that Clang can arrange the code for it. It comes from runs of TLC's own test models and changes nothing but the speed: five examples that were not among them take 88 instead of 133 seconds with one worker (Java: 52). An older Clang can't read the file; then leave `--pgo use=stla.profdata` out. Clang warns that many functions have no profile: those are the ones that none of the runs needed.

**A compiler for specifications (an option).** `./stla -Dstla.compile=true tlc MySpec` turns the actions of a specification into machine code while the model checker runs. What it can't do goes to TLC's evaluator, so messages, traces and counts are TLC's. On 1,336 models of 60 projects that companies and foundations have published, TLC takes 18,783 seconds, and this 6,081; 75 of them are slower with it. With several workers, all of them search together with this code. `-Dstla.compile.deopt=true` says where TLC's evaluator still has to do something, and why.

**It is off by default, because it can still give a wrong result in rare cases.** So run without it for a result that matters. What we know of in 1.0.0:

- It can miss the error that TLC reports for values of different kinds, or report it later: where a specification looks for a value in a union such as `Nat \cup {"none"}`, that is of a set that TLC doesn't list with one that it does.
- It can miss an error in a filter over an intersection such as `{f \in [0..2 -> S] \cap [{0, 1, 2} -> T] : ...}`, where the two sides write the domain of their functions in different ways.
- With `TLCEval` of a tuple or record that has a union or a set of subsets inside, it can make too many states, stop with an error that isn't one, or miss one.
- If one step goes through `SUBSET S` and another one through `S`, where `S` is a set that TLC doesn't list, it can count too many generated states.
- With more than one worker, a specification whose result depends on when TLC lists one of its sets can end without an error that TLC reports.
- It can miss an error where a specification looks for a function in a set of functions with different kinds of arguments, such as `{[z \in {m, 1, 2} |-> 1], [z \in {0, 1, 2} |-> 1]}` with a model value `m`. 0.1.0 does that, too.
- It can miss an error in a function whose values nobody asks for, only its domain, say, if TLC doesn't list one of the members of the domain. 0.1.0 does that, too.
- It can miss an error where a specification looks into the domain of a function of several arguments, or of one over a set such as `S \X T`, that has a name and is used before. 0.1.0 does that, too.
- It can miss an error in a function that has a name in a `LET` or as an argument, if one of its values is used first and all of them later. 0.1.0 does that, too.
- It takes an empty function with several arguments that comes out of a tuple for the empty sequence, where TLC ends with an error. 0.1.0 does that, too.
- It can miss an error of `IsInjective` from the CommunityModules, for a function that has a name and is used before. 0.1.0 does that, too.
- It can miss an error in an invariant with two conditions that use the same name for a function or a set, if a step only changes what one of them reads. 0.1.0 does that, too.
- It rounds `(0 - 1) \div 3` to -1 where no module has `Integers`, only `Naturals`; TLC has 0 there. 0.1.0 does that, too.
- With a `VIEW` such as `<<n, v.f[1]>>`, a run can end with "not a part of a value" where TLC goes on: if `v.f` is a constant function whose domain is a list. 0.1.0 does that, too.
- It can miss an error of TLC in a `VIEW` that asks for `DOMAIN` or `Len` of a function with several arguments, or over a set such as `S \X T`, if no other part of the specification has such a function. 0.1.0 does that, too.
- With more than one worker and more than 32,767 steps from an initial state, it can end with "when writing the disk" where TLC goes on to the end.
- With a large value in a variable and little memory, it can end with "Java heap space" where TLC doesn't.

All of them are repaired already and come with the next release. [DESIGN.md](DESIGN.md) has the details, and all mistakes of earlier versions; [spec/ENGINE.md](spec/ENGINE.md) says how it works.

Without `--lto=thin` you do not need LLD, and the program needs about 40% more time (25.2 s instead of 18.1 s for nine models, both without the profile). Blood also leaves this step out, without a message, when it finds no `ld.lld`. `readelf -p .comment stla` names LLD if it was done.

Your own Java classes work, as long as they need only a small part of the Java library: operators that a `.class` file beside the module or a jar in `-cp` overrides, and the Java part of the [CommunityModules](https://github.com/tlaplus/CommunityModules), for example. An interpreter for Java bytecode runs them. They can use the classes of the tools and the parts of the Java library that are in `jdk/`; that is about a third of the library, see [below](#what-is-missing). For anything else you get a `NoClassDefFoundError` or `NoSuchMethodError`.

## In the browser

Try it: <https://vjeux.github.io/stlaplus/>

`node web/build.mjs --serve` makes a page with the parser, the PlusCal translator and the model checker, as WebAssembly, and shows it on your machine. Its threads are real ones where the page may share memory between them. [`web/README.md`](web/README.md) has the details.

## What is where

- `src/` has one Blood file for each Java file of the TLA+ tools, with the same path, names, order and comments. A translator writes it from the syntax tree of the Java compiler, so to compare a file with its original, open both side by side.
- `runtime/` is written by hand in Blood: memory and its collector, threads, monitors, files, sockets.
- `jdk/` and `ext/` replace the parts of the Java library and of other libraries (Gson, LSP4J, JavaMail, prettier4j) that the tools use. They are written for this project, in Java, to behave like the originals. They are not ports of them, except for JLine, which is the original code. `lib/` has the Blood code made from all of them.
- `gen/` has tables that the translator writes: classes, strings, calls that depend on the class, reflection.
- `web/` has what the version for browsers needs instead of `runtime/native/`, and the page.
- `translator/` is the translator, `tests/` the comparison with Java ([how to run it](tests/README.md)).
- `ocaml/`, `cpp/` and `sml/` have the proof manager and its provers, see below.

[DESIGN.md](DESIGN.md) says how it works. To write `src/`, `lib/` and `gen/` again, with a checkout of tlaplus beside this one and JDK 21:

```
javac $(grep add-exports translator/java.txt) -d /tmp/translator translator/src/stla/*.java
java @translator/java.txt -cp /tmp/translator stla.Main @translator/tools.txt
```

## How it is checked

`tests/compare` runs the Java tools and the port on the same input and compares everything they print, their exit codes, and every file they write, apart from times, process numbers and names of temporary directories. State of 2026-12-24:

- Parser: 1,162 of 1,162 files are the same. XML exporter, TLATeX with its `.dvi` files, and formatter: 1,162 of 1,162 each. PlusCal translator: 148 of 148.
- Model checker on [tlaplus/Examples](https://github.com/tlaplus/Examples): 167 of 167 models are the same. Another 27 were left out because Java needs more than a minute for them.
- Model checker on the test models of tlaplus: 431 of 431, with one worker. With several, TLC itself prints other traces and depths from run to run.
- Small specifications and command lines for as many error messages as possible, among them damaged checkpoints and wrong Java overrides: 532 and 309, all the same apart from what is random in Java too.
- Inputs with mistakes, where the texts of errors have to be the same: about 4,800 copies of modules with one to three small mistakes in each, and the 384 modules in the tests of tlaplus, which have at least one for each error of the parser. All tools say the same about all of them.
- Random specifications in the model checker: 5,499 of 5,499. Random expressions in its evaluator, with how each value is printed, compared and fingerprinted: more than 200,000, all the same.
- Functions of numbers: `Math`, `StrictMath` and what `Double` and `Float` do with texts and bits give the same bits as Java for 230 methods with 20,000 random and special arguments each. `sin`, `exp`, `pow` and four others are Intel's code, as in Java on x86-64.
- Random calls of the Java library in `jdk/`, and random Java programs through the translator, against the JVM. What still differs in the library are details that no tool uses, mostly texts of exceptions for arguments that are `null`.
- The test modules of the CommunityModules, with their Java overrides: 21 of 21.
- The JUnit tests of tlaplus, translated too: 855 test classes ran, and all of them pass and fail like in Java. In another 68 classes no test runs, in Java neither: most are switched off by their authors.
- Distributed TLC: server, workers and fingerprint servers speak the protocol of Java's remote method invocation. One model ran with all mixes of Java and port, for example a server in Java with a worker of the port, and each printed the same. TLC itself refuses this mode at the moment, because its fingerprint sets cannot be sent to workers any more since February 2026; the test uses a class that brings that back.
- Serialization: about 100 kinds of objects give the same bytes.
- Languages and encodings: a program that prints everything that depends on them (numbers, dates, small and capital letters, names of files, messages of the system) says the same, byte for byte, in all 885 locales of the C library. Of 20,000 random combinations of properties such as `user.language` and `stdout.encoding` one differs: dates of `zh_SG` together with the formats of another region (`u-rg`). All 173 character sets of Java read every sequence of up to three bytes and write every character as they do there.

**A limit on the depth and several workers.** If a specification limits the search with `TLCGet("level")`, TLC can miss states within the limit, and so an error, when more than one worker runs ([tlaplus#1569](https://github.com/tlaplus/tlaplus/issues/1569)). The port follows TLC in this. Use `-workers 1` for such specifications.

## The proof manager and its provers

Each is a program of its own, translated from its original sources in the same way:

- [`ocaml/`](ocaml/README.md): tlapm, its translator for temporal logic, and Zenon.
- [`cpp/`](cpp/README.md): Z3 and LS4.
- [`sml/`](sml): the part of Isabelle that the TLA+ theory needs, with the theory itself. Versions before commit `1f44ff01` lacked 46 checks of the original and could accept a proof that Isabelle refuses. They are back, and [its page](sml/README.md#whether-something-got-lost) says how the rest was searched for more of this kind. It is a translation that was compared with the original, not a verified program: for a result that matters, let Isabelle check it, too.

They have been compared with the originals one by one, and all together: with only ported programs, tlapm proves the same obligations as the original installation in all 579 modules, 6,217 obligations. A few proofs come close to a time limit of tlapm, so on a busy machine a run can end differently, with the original too. Their pages say how, and what is open.

## What is missing

- HTTPS and stack traces.
- REPL: the editor that opens with Ctrl-X Ctrl-E.
- Debugger: when a front end sends something that is no proper message, or goes away while an answer is on its way, the messages on the standard error stream differ from Java's. Replies to a failed request have no stack trace.
- Recursion goes about four times as deep as in Java by default, so an operator that ends there with a `StackOverflowError` can work here. With `-Xss64m` it is 1.5 to 2.5 times as deep.
- Memory: objects and the stacks of threads share 16 GiB of addresses, so `-Xmx` gives at most 15 GiB. With an `-Xss` of more than 16 MB it is less, down to 12 GiB from 64 MB on. With very little memory, such as `-Xmx64m`, a run can end with "Java heap space" where it doesn't in Java.
- Options of `java` that need a Java virtual machine: agents and modules are refused, and `-Xlog`, `-XX:+HeapDumpOnOutOfMemoryError` and `-XX:+PrintFlagsFinal` do nothing.
- Started without `-XX:+UseParallelGC`, TLC says in Java that this would be faster. There is only one collector here, so that warning does not come, unless you name another one, such as `-XX:+UseSerialGC`.
- TLC's usage statistics are not sent: they need HTTPS.
- Mail with the result (`-Dresult.mail.address`): the name server is only asked over TCP, and only the first one. Where it does not answer that way, no mail is sent and the exit code is 1. The mail itself has the same text and files, but another encoding.
- `-suppressMessages` and `-messagesAsErrors` with several codes in common: the message lists them in another order.
- For your own Java classes: most of the Java library. 490 of the 1,268 public classes of its module `java.base` are there, with 4,588 of 12,629 public methods. Missing are, among others, `WeakReference`, `ForkJoinPool`, `MessageDigest`, `LocalDate` and most of `java.time`, parallel streams, most of `java.util.concurrent`, names of languages and countries, currencies, and `Collator`.
- Regular expressions of your own, also in `CSVRead` of the CommunityModules: some wrong ones are accepted (`a**`), a few right ones are not (`\X`), and `\b`, `^` with MULTILINE and CASE_INSENSITIVE differ in rare cases. 1.5% of 120,000 random ones gave another result.
- Speed: it starts faster than Java, but long runs of the model checker take 1.2 to 1.7 times as long (six examples that take Java more than 17 seconds, one worker, built with the profile) without the compiler for specifications. The difference lies in evaluating expressions, where Java's compiler is faster.
- The proof manager and its provers in the browser.
- The Toolbox, which is an Eclipse application.

## License

MIT, like the TLA+ tools. See [LICENSE](LICENSE). The words and patterns of other languages in `resources/tables` come from the Unicode CLDR project and have [its license](resources/tables/UNICODE-LICENSE.txt). JLine has its [own license](ext/jline/LICENSE) (BSD). `StrictMath` follows fdlibm (Sun Microsystems), and `IntelMath` comes from Intel's math library as it is in Android; their licenses stand at the top of the two files in `jdk/java/lang`.

The compiler for specifications in `spec/` follows the design of [blood-tla](https://github.com/BeLazy167/blood-tla) by BeLazy167: how a state is kept in few bits, how the search and its table work, that the program writes machine code itself, and that the evaluator works out once what has no code of its own. The files that follow it say so at their top. It has the MIT license, too: [spec/LICENSE-blood-tla](spec/LICENSE-blood-tla).

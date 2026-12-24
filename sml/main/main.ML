(*  Title:      main.ML

The program around Isabelle, translated like the rest: it builds the sessions Pure and TLA+, which is what the Scala part
of Isabelle does otherwise, and runs theories in them. It takes the arguments with which tlapm starts Poly/ML, too.
*)

structure Main =
struct

(* system options *)

(*Reads the declarations of a file etc/options, as options.scala does.*)
local

val keywords =
  Keyword.empty_keywords |> Keyword.add_keywords
    (map (fn s => ((s, Position.none), Keyword.no_spec)) [":", "=", "--", "(", ")", "-", "for", "public", "standard"] @
     map (fn s => ((s, Position.none), Keyword.command_spec (Keyword.diag, []))) ["section", "option"]);

val nat = Parse.nat >> string_of_int;
val value = Parse.$$$ "-" |-- (nat || Parse.float_number) >> prefix "-" || nat || Parse.float_number || Parse.name;
val standard = Parse.$$$ "(" -- Parse.$$$ "standard" -- Scan.option value -- Parse.$$$ ")";

val entry =
  Parse.command_name "section" |-- Parse.!!! Parse.embedded >> K NONE ||
  Scan.option (Parse.$$$ "public") -- Parse.command_name "option" |--
    Parse.!!! (Parse.name_position -- (Parse.$$$ ":" |-- Parse.name) -- (Parse.$$$ "=" |-- value) --|
      Scan.option standard --| Scan.option (Parse.$$$ "for" -- Scan.repeat Parse.name) --|
      Scan.option (Parse.$$$ "--" -- Parse.embedded)) >> SOME;

in

fun read_options path options =
  Token.explode keywords (Position.file (File.symbolic_path path)) (File.read path)
  |> filter Token.is_proper
  |> Scan.error (Scan.finite Token.stopper (Scan.repeat entry --| Scan.ahead Parse.eof))
  |> #1 |> map_filter I
  |> (fn entries => fold (fn (((name, pos), typ), value) =>
      Options.declare {pos = pos, name = name, typ = typ, value = value}) entries options);

end;

(*Writes them in the form in which an ML process gets them: a file that ISABELLE_PROCESS_OPTIONS names.*)
fun write_options from to =
  File.write (Path.explode to)
    (YXML.string_of_body (Options.encode (read_options (Path.explode from) Options.empty)));


(*What the command line says about options, as "isabelle process" has it: NAME=VAL, or only NAME.*)
val settings = Unsynchronized.ref (I: Options.T -> Options.T);
fun load_options () = (Options.load_default (); Options.set_default (! settings (Options.default ())));
fun set_option decl =
  let val (name, value) = the_default (decl, "true") (first_field "=" decl) in
    Unsynchronized.change settings (fn f => f #> Options.update name value);
    load_options ();
    Isabelle_Process.init_options ()
  end;


(* sessions *)

val sessions = ["Pure", "TLA+"];
val global_theories = [("Pure", "Pure"), ("ML_Bootstrap", "Pure"), ("Constant", "TLA+"), ("Zenon", "TLA+")];

fun init_session directories loaded_theories =
  Resources.init_session
   {session_positions = map (rpair []) sessions,
    session_directories = directories,
    command_timings = [],
    load_commands = [("", Position.none)],
    scala_functions = [],
    global_theories = global_theories,
    loaded_theories = loaded_theories};

fun build_theories session (options, theories) =
 (Options.set_default options;
  Isabelle_Process.init_options ();
  ignore (Thy_Info.use_theories options session (map (rpair Position.none) theories)));

fun build_session directories loaded_theories name theories =
  let
    val _ = load_options ();
    val _ = init_session directories loaded_theories;
    val _ = Session.init name;
    val _ = List.app (fn (update, thys) => build_theories name (update (Options.default ()), thys)) theories;
    val _ = Session.finish ();
    val _ = Resources.finish_session_base ();
    val _ = if name = Context.PureN then Theory.install_pure (Thy_Info.get_theory Context.PureN) else ();
    val _ = Future.shutdown ();
    val _ = Execution.reset ();
    val _ = Options.reset_default ();
  in Thy_Info.get_names () end;

(*From the files ROOT of both sessions.*)
fun build () =
  let
    val directories = [("~~/src/Pure", "Pure"), ("~~/src/TLA+", "TLA+")];
    val options =
      Options.put_int "threads" 1 #> Options.put_bool "export_proofs" true #> Options.put_bool "export_standard_proofs" true #>
      Options.put_bool "prune_proofs" false;
    val loaded = build_session directories [] "Pure" [(options, ["Pure"]), (options, ["ML_Bootstrap", "Sessions"])];
    val loaded = build_session directories loaded "TLA+" [(I, ["Constant", "Zenon"])];
  in
    (*what a new process does before it runs a theory*)
    settings := I;
    load_options ();
    init_session directories loaded;
    Isabelle_Process.init_options ()
  end;


(* everything that the theories have proved, for comparison with the original *)

fun raw_typ (Type (a, Ts)) = "(" :: a :: maps raw_typ Ts @ [")"]
  | raw_typ (TFree (a, S)) = ["(free ", a, " ", commas S, ")"]
  | raw_typ (TVar ((a, i), S)) = ["(var ", a, " ", string_of_int i, " ", commas S, ")"];

fun raw_term (Const (a, T)) = ["(const ", a] @ raw_typ T @ [")"]
  | raw_term (Free (a, T)) = ["(free ", a] @ raw_typ T @ [")"]
  | raw_term (Var ((a, i), T)) = ["(var ", a, " ", string_of_int i] @ raw_typ T @ [")"]
  | raw_term (Bound i) = ["(bound ", string_of_int i, ")"]
  | raw_term (Abs (a, T, t)) = ["(abs ", a] @ raw_typ T @ raw_term t @ [")"]
  | raw_term (t $ u) = "(app " :: raw_term t @ raw_term u @ [")"];

fun write_facts file =
  let
    val out = TextIO.openOut file;
    fun line ss = TextIO.output (out, implode ss ^ "\n");
    fun digest ss = SHA1.rep (SHA1.digest (implode ss));
    fun theory name =
      let
        val thy = Thy_Info.get_theory name;
        val parents = Theory.parents_of thy;
        val print = Syntax.string_of_term_global thy;
        fun thm name (i, th) =
          let val prop = Thm.full_prop_of th in
            line [name, "(", string_of_int (i + 1), ") [", string_of_int (Thm.maxidx_of th), ", ", string_of_int (length (Thm.hyps_of th)),
              ", ", commas (map (#1 o #1) (Thm_Deps.all_oracles [th])), "] ", digest (raw_term prop), " ", print prop]
          end;
        fun fact (name, ths) = List.app (thm name) (map_index I (map (Thm.transfer thy) ths));
        fun axiom (name, t) = line ["axiom ", name, " ", digest (raw_term t), " ", print t];
        fun const (name, (T, abbrev)) =
          line ["const ", name, " ", Syntax.string_of_typ_global thy T, (case abbrev of SOME t => " = " ^ print t | NONE => "")];
        val parent_consts = Symtab.make_set (maps (map #1 o #constants o Consts.dest o Sign.consts_of) parents);
      in
        line ["theory ", name];
        #constants (Consts.dest (Sign.consts_of thy)) |> filter_out (Symtab.defined parent_consts o #1) |> sort_by #1 |> List.app const;
        Name_Space.dest_table (Theory.axiom_table thy) |> sort_by #1 |> List.app axiom;
        Facts.dest_static false (map Global_Theory.facts_of parents) (Global_Theory.facts_of thy) |> sort_by #1 |> List.app fact
      end;
  in List.app theory (Thy_Info.get_names ()); TextIO.closeOut out end;


(* what must be refused: the original prints the same *)

local

fun check name f = writeln (name ^ ": " ^ (case Exn.result f () of Exn.Res s => "ACCEPTED " ^ s | Exn.Exn exn => Runtime.exn_message exn));

in

(*Mistakes that no theory can make, because the ML code before them does not let them through: they go to the kernel, and to other
  functions that check something, directly. The first ones have nothing wrong, to see that they would be accepted.*)
fun check_refusals () =
  let
    val thy = Thy_Info.get_theory (the (find_first (fn name => Long_Name.base_name name = "Constant") (Thy_Info.get_names ())));
    val ctxt = Proof_Context.init_global thy;
    val cterm = Thm.global_cterm_of thy;
    fun prop s = cterm (Syntax.read_prop ctxt s);
    fun text th = Thm.string_of_thm_global (Thm.theory_of_thm th) th;
    fun result name f = check name (fn () => let val th = f () in Thm.consolidate [th]; text th end);
    fun results name f = check name (fn () => (case Seq.pull (f ()) of NONE => "nothing" | SOME (th, _) => text th));

    val P = prop "PROP P";
    val Q = prop "PROP Q";
    val PQ = prop "PROP P ==> PROP Q";
    val same = Thm.trivial P;
    val a = Free ("a", propT);
    val f = Free ("f", propT --> propT);
    fun eq (t, u) = Thm.assume (cterm (Logic.mk_equals (t, u)));

    (*other theories*)
    val thy' = Sign.add_consts [(Binding.name "other", propT, NoSyn)] thy;
    val same' = Thm.trivial (Thm.global_cterm_of thy' (Thm.term_of P));
    val thy2 = Sign.add_consts [(Binding.name "another", propT, NoSyn)] thy;
    val same2 = Thm.trivial (Thm.global_cterm_of thy2 (Thm.term_of P));

    (*theorems with an equation of flexible terms, with sorts that do not occur, and with open constraints for sorts*)
    fun flexible i = Thm.trivial (cterm (Var (("p", i), propT --> propT) $ Var (("x", i), propT)));
    val bicompose = Thm.bicompose NONE {flatten = false, match = false, incremented = true};
    val flex = (case Seq.pull (bicompose (false, flexible 1, 1) 1 (flexible 0)) of SOME (th, _) => th | NONE => same);
    val thy_class = Sign.primitive_class (Binding.name "other_class", []) thy;
    val class = Sign.full_name thy_class (Binding.name "other_class");
    val cterm_class = Thm.global_cterm_of thy_class;
    val sorted = Thm.trivial (Thm.weaken_sorts [[class]] (cterm_class (Thm.term_of P)));
    val open_type = (("'a", 0), [class]);
    val general = Thm.trim_context (Thm.reflexive (cterm_class (Var (("x", 0), TVar open_type))));
    fun open_constraints () =
      Thm.instantiate (TVars.make1 (open_type, Thm.trim_context_ctyp (Thm.global_ctyp_of thy_class propT)), Vars.empty) general;

    (*a theorem that is said to come from another thread*)
    fun promised th ct = Thm.future (Future.value th) ct;

    (*the state of a proof of P ==> P, with something else as its goal*)
    fun proof t = Proof.theorem NONE (K I) [[(t, [])]] ctxt;
    fun state_with th = Proof.refine_singleton (Method.Basic (fn _ => Method.SIMPLE_METHOD (fn _ => Seq.single th))) (proof (Thm.prop_of same));
    fun proved ctxt' t =
      Proof.theorem NONE (K I) [[(t, [])]] ctxt'
      |> Proof.refine_singleton (Method.Basic (fn _ => Method.SIMPLE_METHOD (Thm.assumption NONE 1)))
      |> Proof.raw_goal |> #goal;
    fun done state = (Proof.global_done_proof state; "done");
  in
    result "future" (fn () => promised same (Thm.cprop_of same));
    result "future, another proposition" (fn () => promised (Thm.trivial Q) (Thm.cprop_of same));
    result "future, another theory" (fn () => promised same' (Thm.cprop_of same));
    result "future, with a hypothesis" (fn () => promised (Thm.assume P) P);
    check "equations of flexible terms" (fn () => string_of_int (length (Thm.tpairs_of flex)));
    result "future, with an equation of flexible terms" (fn () => promised flex (cterm (Thm.prop_of flex)));
    check "sorts that do not occur" (fn () => string_of_int (length (Thm.shyps_of sorted)));
    result "future, with a sort that does not occur" (fn () => promised sorted (cterm_class (Thm.prop_of sorted)));
    result "future, with open constraints" (fn () => let val th = open_constraints () in promised th (Thm.trim_context_cterm (Thm.cprop_of th)) end);
    result "future that needs itself" (fn () =>
      let val x = Future.promise (fn () => ()); val th = Thm.future x P in Future.fulfill x th; th end);
    result "future, no proposition" (fn () => promised same (cterm (Free ("x", propT --> propT))));

    result "unconstrainT" (fn () => Thm.unconstrainT (Thm.trivial (cterm (Var (("P", 0), propT)))));
    result "unconstrainT, with a hypothesis" (fn () => Thm.unconstrainT (Thm.assume P));
    result "unconstrainT, with an equation of flexible terms" (fn () => Thm.unconstrainT flex);
    result "unconstrainT, with a free type" (fn () => Thm.unconstrainT (Thm.reflexive (cterm (Free ("x", TFree ("'a", []))))));

    result "assume, no proposition" (fn () => Thm.assume (cterm f));
    result "assume, with a variable" (fn () => Thm.assume (cterm (Var (("P", 0), propT))));
    result "implies_intr, no proposition" (fn () => Thm.implies_intr (cterm f) same);
    result "implies_elim" (fn () => Thm.implies_elim (Thm.assume PQ) (Thm.assume P));
    result "implies_elim, another premise" (fn () => Thm.implies_elim (Thm.assume PQ) (Thm.assume Q));
    result "implies_elim, no implication" (fn () => Thm.implies_elim (Thm.assume P) (Thm.assume P));
    result "implies_elim, two theories" (fn () => Thm.implies_elim (Thm.assume (Thm.global_cterm_of thy' (Thm.term_of PQ))) (Thm.assume (Thm.global_cterm_of thy2 (Thm.term_of P))));
    result "forall_intr" (fn () => Thm.forall_intr P same);
    result "forall_intr, variable in a hypothesis" (fn () => Thm.forall_intr P (Thm.assume P));
    result "forall_intr, no variable" (fn () => Thm.forall_intr PQ same);
    result "forall_elim, another type" (fn () => Thm.forall_elim (cterm f) (Thm.forall_intr P same));
    result "forall_elim, no quantifier" (fn () => Thm.forall_elim P same);
    result "symmetric, no equation" (fn () => Thm.symmetric same);
    result "transitive, another term in the middle" (fn () => Thm.transitive (eq (a, Thm.term_of P)) (eq (Thm.term_of Q, a)));
    result "transitive, no equation" (fn () => Thm.transitive same same);
    result "beta_conversion, no redex" (fn () => Thm.beta_conversion false P);
    result "abstract_rule, variable in a hypothesis" (fn () => Thm.abstract_rule "x" P (eq (Thm.term_of P, a)));
    result "abstract_rule, no variable" (fn () => Thm.abstract_rule "x" PQ (Thm.reflexive P));
    result "combination, another type" (fn () => Thm.combination (Thm.reflexive (cterm f)) (Thm.reflexive (cterm f)));
    result "combination, no function" (fn () => Thm.combination (Thm.reflexive P) (Thm.reflexive P));
    result "equal_intr, not the converse" (fn () => Thm.equal_intr (Thm.assume PQ) (Thm.assume PQ));
    result "equal_elim, another proposition" (fn () => Thm.equal_elim (eq (Thm.term_of P, Thm.term_of Q)) (Thm.assume Q));
    result "equal_elim, no equation" (fn () => Thm.equal_elim same (Thm.assume P));
    result "instantiate, another type" (fn () => Thm.instantiate (TVars.empty, Vars.make1 ((("p", 0), propT), cterm f)) (Thm.trivial (cterm (Var (("p", 0), propT)))));
    result "generalize, in a hypothesis" (fn () => Thm.generalize (Names.empty, Names.make_set ["P"]) 1 (Thm.assume P));
    result "trivial, no proposition" (fn () => Thm.trivial (cterm f));
    result "of_class, not in the class" (fn () => Thm.of_class (Thm.global_ctyp_of thy_class propT, class));
    result "axiom, unknown" (fn () => Thm.axiom thy "no.such.axiom");
    result "weaken, no proposition" (fn () => Thm.weaken (cterm f) same);
    result "weaken, with a variable" (fn () => Thm.weaken (cterm (Var (("P", 0), propT))) same);
    results "assumption, no such goal" (fn () => Thm.assumption NONE 2 same);
    results "assumption, another proposition" (fn () => Thm.assumption NONE 1 (Thm.trivial PQ));
    result "eq_assumption, another proposition" (fn () => Thm.eq_assumption 1 (Thm.assume PQ));
    result "rotate_rule, too far" (fn () => Thm.rotate_rule 5 1 same);
    result "permute_prems, too many" (fn () => Thm.permute_prems 3 1 same);
    result "lift_rule, no proposition" (fn () => Thm.lift_rule (cterm f) same);
    result "incr_indexes, negative" (fn () => Thm.incr_indexes ~1 same);
    results "bicompose, no such goal" (fn () => bicompose (false, same, 1) 2 same);
    results "bicompose, another proposition" (fn () => bicompose (false, Thm.trivial Q, 1) 1 (Thm.assume PQ));
    check "apply, another type" (fn () => (Thm.apply (cterm f) (cterm f); "applied"));
    check "dest_comb, no application" (fn () => (Thm.dest_comb P; "taken apart"));
    check "certify, bad type" (fn () => (cterm (a $ a); "certified"));
    check "certify, unknown constant" (fn () => (cterm (Const ("no.such.const", propT)); "certified"));
    check "certify, constant with another type" (fn () => (cterm (Const ("Pure.prop", propT)); "certified"));
    check "certify, loose bound variable" (fn () => (cterm (Bound 0); "certified"));
    check "certify, another theory" (fn () => (Thm.global_cterm_of thy (Const (Sign.full_name thy' (Binding.name "other"), propT)); "certified"));
    check "axiom with a sort" (fn () => (Theory.add_axiom (Proof_Context.init_global thy_class) (Binding.name "bad", Logic.mk_equals (Free ("x", TFree ("'a", [class])), Free ("x", TFree ("'a", [class])))) thy_class; "added"));
    check "a second dummy type" (fn () => (Sign.add_types_global [(Binding.name "dummy", 0, NoSyn)] thy; "added"));

    result "goal" (fn () => Goal.prove ctxt [] [] (Thm.prop_of same) (fn _ => Thm.assumption NONE 1));
    result "goal, state from another theory" (fn () => Goal.prove ctxt [] [] (Thm.prop_of same) (fn _ => fn _ => Seq.single same'));
    result "goal, another theorem" (fn () => Goal.prove ctxt [] [] (Thm.prop_of same) (fn _ => fn _ => Seq.single (Goal.init Q)));
    result "goal, not finished" (fn () => Goal.prove ctxt [] [] (Thm.prop_of same) (K all_tac));
    check "proof" (fn () => done (state_with (proved ctxt (Thm.prop_of same))));
    check "proof, state from another theory" (fn () => done (state_with (proved (Proof_Context.init_global thy') (Thm.prop_of same))));
    check "proof, its theory taken away" (fn () =>
      done (Proof.theorem NONE (K I) [[(Thm.prop_of same, [])]] (Proof_Context.init_global thy')
        |> Proof.refine_singleton (Method.Basic (fn _ => Method.SIMPLE_METHOD (Thm.assumption NONE 1))) |> Proof.map_context (K ctxt)));
    check "proof, another theorem" (fn () => done (state_with (proved ctxt (Thm.prop_of (Thm.trivial Q)))));
    check "proof, not finished" (fn () => done (proof (Thm.term_of P)));
    check "proof, not finished, without its goal" (fn () => done (state_with same));
    check "proof in a future, with a variable" (fn () => (Proof.future_proof (fn _ => Future.value ((), ctxt)) (proof (Var (("P", 0), propT))); "forked"));

    check "abbreviation with a variable" (fn () => (Sign.add_abbrev "" (Binding.name "refusal", Var (("x", 0), propT)) thy; "added"));
    check "locale with equations" (fn () =>
      let
        val ctxt' = Proof_Context.init_global (#2 (Expression.add_locale (Binding.name "refusal") Binding.empty [] ([], []) [] thy) |> Local_Theory.exit_global);
        val expr = [(("refusal", Position.none), (("", false), (Expression.Positional [], [(Binding.empty_atts, "PROP P == PROP P")])))];
      in (Expression.read_declaration (expr, []) I [] ctxt'; "read") end);
    check "option with another type" (fn () => (Config.put (Config.declare ("refusal", Position.none) (K (Config.Bool true))) (Config.Int 3) ctxt; "put"));
    check "system option with an unknown type" (fn () => (Options.declare {pos = Position.none, name = "refusal", typ = "nat", value = "1"} Options.empty; "declared"));
    check "system option, twice" (fn () => (fold (K (Options.declare {pos = Position.none, name = "refusal", typ = "int", value = "1"})) [1, 2] Options.empty; "declared"));
    check "command without a keyword" (fn () =>
      (Context.setmp_generic_context (SOME (Context.Theory thy)) (fn () => Outer_Syntax.command ("no_such_command", Position.none) "refusal" (Scan.succeed (Toplevel.keep (K ())))) (); "added"));
    check "name with a dot" (fn () => Name_Space.full_name Name_Space.global_naming (Binding.name "a.b"));
    check "name that is reserved" (fn () => Name_Space.full_name Name_Space.global_naming (Binding.name "__"));
    check "name with a quote" (fn () => Name_Space.full_name Name_Space.global_naming (Binding.name "a\"b"));
    check "declaration without a name" (fn () => #1 (Name_Space.declare (Context.Theory thy) true Binding.empty (Name_Space.empty "refusal")));
    check "alias without a name" (fn () =>
      let val (name, space) = Name_Space.declare (Context.Theory thy) true (Binding.name "x") (Name_Space.empty "refusal")
      in (Name_Space.alias Name_Space.global_naming Binding.empty name space; "added") end);
    check "file without a name" (fn () => Path.implode (File.full_path Path.current Path.current));
    check "the version that runs" (fn () => (Document.remove_versions [Document_ID.none] Document.init_state; "removed"));
    check "program of a theorem without one" (fn () => (Extraction.extract [(Global_Theory.get_thm thy "trueI", [])] thy; "extracted"))
  end;

end;


(* threads: the original prints the same *)

local

fun report name f =
  let
    fun text exn =
      if Exn.is_interrupt exn then "interrupt"
      else (case exn of Timeout.TIMEOUT _ => "timeout" | _ => "exception " ^ Runtime.exn_message exn);
  in writeln (name ^ ": " ^ (case Exn.result f () of Exn.Res s => s | Exn.Exn exn => text exn)) end;

fun fib n = if n < 2 then n else fib (n - 1) + fib (n - 2);
fun forever n = forever (n + 1);
fun depth n = if n = 0 then 0 else 1 + depth (n - 1);
fun deeper n = 1 + deeper (n + 1);
fun deeper_list xs = 0 :: deeper_list (1 :: xs);
fun repeat 0 _ = () | repeat n f = (f (); repeat (n - 1) f);
fun thread name = Isabelle_Thread.params name |> Isabelle_Thread.interrupts;
fun result_text (Exn.Res _) = "ended" | result_text (Exn.Exn exn) = if Exn.is_interrupt exn then "interrupt" else "exception";

in

fun check_threads () =
 (report "parallel map" (fn () => string_of_int (Integer.sum (Par_List.map fib (replicate 64 20))));
  report "parallel results" (fn () =>
    commas (Future.forked_results {name = "check", deps = []} (map (fn i => fn () => if i mod 3 = 0 then error "no" else i) [1, 2, 4, 5]) |> map result_text));
  report "error in a future" (fn () => string_of_int (Integer.sum (Par_List.map (fn i => if i = 3 then error "no" else i) [1, 2, 3])));
  report "first solution" (fn () => (case Par_List.get_some (fn i => if i = 37 then SOME i else NONE) (1 upto 50) of SOME i => string_of_int i | NONE => "none"));
  report "timeout" (fn () => (Timeout.apply (seconds 0.2) forever 0; "ended"));
  report "no timeout" (fn () => string_of_int (Timeout.apply (seconds 60.0) fib 15));
  report "timeout in a future" (fn () => Future.join (Future.fork (fn () => (Timeout.apply (seconds 0.2) forever 0; "ended"))));
  report "cancelled group" (fn () =>
    let
      val group = Future.new_group NONE;
      val started = Synchronized.var "started" 0;
      val xs = Future.forks {name = "check", group = SOME group, deps = [], pri = 0, interrupts = true}
        (replicate 3 (fn () => (Synchronized.change started (fn n => n + 1); forever 0)));
      val _ = Synchronized.guarded_access started (fn n => if n = 3 then SOME ((), n) else NONE);
      val _ = Future.cancel_group group;
    in commas (map (result_text o Future.join_result) xs) end);
  report "lock" (fn () =>
    let
      val count = Synchronized.var "count" 0;
      val threads = map (fn i => Isabelle_Thread.fork (thread ("check" ^ string_of_int i))
        (fn () => repeat 20000 (fn () => Synchronized.change count (fn n => n + 1)))) (1 upto 8);
      val _ = List.app Isabelle_Thread.join threads;
    in string_of_int (Synchronized.value count) end);
  report "queue" (fn () =>
    let
      (*two threads that write and two that read, with room for ten numbers*)
      val queue = Synchronized.var "queue" ([]: int list);
      val sum = Synchronized.var "sum" 0;
      fun put i = Synchronized.guarded_access queue (fn xs => if length xs < 10 then SOME ((), xs @ [i]) else NONE);
      fun get () = Synchronized.guarded_access queue (fn [] => NONE | x :: xs => SOME (x, xs));
      val writers = map (fn i => Isabelle_Thread.fork (thread "writer") (fn () => List.app put (i upto i + 4999))) [1, 5001];
      val readers = map (fn _ => Isabelle_Thread.fork (thread "reader")
        (fn () => repeat 5000 (fn () => let val x = get () in Synchronized.change sum (fn n => n + x) end))) [1, 2];
      val _ = List.app Isabelle_Thread.join (writers @ readers);
    in string_of_int (Synchronized.value sum) ^ ", left " ^ string_of_int (length (Synchronized.value queue)) end);
  report "interrupted thread" (fn () =>
    let
      val state = Synchronized.var "state" "";
      fun set s = Synchronized.change state (fn t => t ^ s);
      fun wait s = Synchronized.guarded_access state (fn t => if String.isSuffix s t then SOME ((), t) else NONE);
      val t = Isabelle_Thread.fork (thread "check") (fn () => (set "a"; forever 0) handle exn => (set (if Exn.is_interrupt exn then "b" else "c"); []) |> K ());
      val _ = wait "a";
      val _ = Isabelle_Thread.interrupt_thread t;
      val _ = Isabelle_Thread.join t;
    in Synchronized.value state ^ ", " ^ Bool.toString (Isabelle_Thread.is_active t) end);
  report "masked interrupt" (fn () =>
    let
      val state = Synchronized.var "state" "";
      fun set s = Synchronized.change state (fn t => t ^ s);
      fun wait s = Synchronized.guarded_access state (fn t => if String.isSuffix s t then SOME ((), t) else NONE);
      val t = Isabelle_Thread.fork (thread "check") (fn () =>
        Thread_Attributes.uninterruptible (fn run => fn () =>
          (set "a"; wait "x"; ignore (fib 15); set "b"; run forever 0; set "c") handle exn => set (if Exn.is_interrupt exn then "d" else "e")) ());
      val _ = wait "a";
      val _ = Isabelle_Thread.interrupt_thread t;
      val _ = set "x";
      val _ = Isabelle_Thread.join t;
    in Synchronized.value state end);
  report "lazy value" (fn () =>
    let
      val count = Synchronized.var "count" 0;
      val x = Lazy.lazy (fn () => (Synchronized.change count (fn n => n + 1); fib 18));
      val ys = Par_List.map (fn _ => Lazy.force x) (1 upto 16);
    in string_of_int (Integer.sum ys) ^ ", computed " ^ string_of_int (Synchronized.value count) end);
  report "timer" (fn () =>
    let
      val fired = Synchronized.var "fired" false;
      val _ = Event_Timer.request {physical = false} (Time.now () + seconds 0.1) (fn () => Synchronized.change fired (K true));
      val _ = Synchronized.timed_access fired (fn _ => SOME (Time.now () + seconds 10.0)) (fn b => if b then SOME ((), b) else NONE);
    in Bool.toString (Synchronized.value fired) end);
  report "deep recursion" (fn () => string_of_int (Integer.sum (Par_List.map depth (replicate 4 1000000))));
  report "endless recursion" (fn () => result_text (Future.join_result (Future.fork (fn () => deeper 0))));
  report "endless list" (fn () => result_text (Future.join_result (Future.fork (fn () => deeper_list [])))));

end;


(* saved states *)

(*Writes everything into a file, and ends. The translator puts a function of the runtime here.*)
fun write_state (_: string) : unit = raise Fail "Only the translated program can do this";

fun save_image file =
 (TextIO.flushOut TextIO.stdOut;
  TextIO.flushOut TextIO.stdErr;
  write_state file);


(* the texts with which tlapm starts Poly/ML *)

fun eval text =
  let
    val toks = ML_Lex.tokenize text |> filter_out ML_Lex.is_improper |> map ML_Lex.content_of;
    fun string s = the_default "" (String.fromString (String.substring (s, 1, size s - 2)));
    val _ =
      (case toks of
        "PolyML.SaveState.loadHierarchy" :: _ => ()  (*was loaded before*)
      | ["(", "use_thy", file, ";", "writeln", msg, ")"] =>
          (Runtime.toplevel_program (fn () => Thy_Info.use_thy (string file)); writeln (string msg))
      | _ => error ("This is not Poly/ML: it only knows the texts with which tlapm starts that, not " ^ quote text));
  in TextIO.print "val it = (): unit\n" end
  handle Runtime.TOPLEVEL_ERROR => (TextIO.print "Exception- TOPLEVEL_ERROR raised\n"; OS.Process.exit OS.Process.failure);


(* command line *)

fun arguments args =
  (case args of
    [] => ()
  | "--build" :: _ :: rest => (build (); arguments rest)  (*the runtime took the directory for ISABELLE_HOME*)
  | "-o" :: decl :: rest => (set_option decl; arguments rest)
  | "--options" :: from :: to :: rest => (write_options from to; arguments rest)
  | "--theory" :: file :: rest => (Thy_Info.use_thy file; writeln "((TLAPS SUCCESS))"; arguments rest)
  | "--eval" :: text :: rest => (eval text; arguments rest)
  | "--image" :: _ :: rest => arguments rest  (*was loaded before*)
  | "--save" :: file :: rest => (save_image file; arguments rest)
  | "--threads" :: rest => (check_threads (); arguments rest)
  | "--refusals" :: rest => (check_refusals (); arguments rest)
  | "--facts" :: file :: rest => (write_facts file; arguments rest)
  | arg :: _ => error ("bad argument: " ^ quote arg));

fun run () =
 (Private_Output.protocol_message_fn := (fn _ => fn _ => ());
  (if take 1 (CommandLine.arguments ()) = ["--eval"] then TextIO.print "Poly/ML 5.9.1 Release\n" else ();
    arguments (CommandLine.arguments ()); OS.Process.exit OS.Process.success)
    handle exn => (Output.error_message (Runtime.exn_message exn); OS.Process.exit OS.Process.failure));

end;

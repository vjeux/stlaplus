(*  Title:      main.ML

The program around Isabelle, translated like the rest: it builds the sessions Pure and TLA+, which is what the Scala part
of Isabelle does otherwise, and runs theories in them.
*)

structure Main =
struct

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
    val _ = Options.load_default ();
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
fun build pure_dir tla_dir =
  let
    val directories = [(pure_dir, "Pure"), (tla_dir, "TLA+")];
    val options =
      Options.put_int "threads" 1 #> Options.put_bool "export_proofs" true #> Options.put_bool "export_standard_proofs" true #>
      Options.put_bool "prune_proofs" false;
    val loaded = build_session directories [] "Pure" [(options, ["Pure"]), (options, ["ML_Bootstrap", "Sessions"])];
    val loaded = build_session directories loaded "TLA+" [(I, ["Constant", "Zenon"])];
  in
    (*what a new process does before it runs a theory*)
    Options.load_default ();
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


(* saved states *)

(*Writes everything into a file, and ends. The translator puts a function of the runtime here.*)
fun write_state (_: string) : unit = raise Fail "Only the translated program can do this";

fun save_image file =
 (TextIO.flushOut TextIO.stdOut;
  TextIO.flushOut TextIO.stdErr;
  write_state file);


(* command line *)

fun arguments args =
  (case args of
    [] => ()
  | "--build" :: pure_dir :: tla_dir :: rest => (build pure_dir tla_dir; arguments rest)
  | "--theory" :: file :: rest => (Thy_Info.use_thy file; writeln "((TLAPS SUCCESS))"; arguments rest)
  | "--image" :: _ :: rest => arguments rest  (*was loaded before*)
  | "--save" :: file :: rest => (save_image file; arguments rest)
  | "--facts" :: file :: rest => (write_facts file; arguments rest)
  | arg :: _ => error ("bad argument: " ^ quote arg));

fun run () =
 (Private_Output.protocol_message_fn := (fn _ => fn _ => ());
  (arguments (CommandLine.arguments ()); OS.Process.exit OS.Process.success)
    handle exn => (Output.error_message (Runtime.exn_message exn); OS.Process.exit OS.Process.failure));

end;

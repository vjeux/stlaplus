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
    fun set names options = fold (fn name => Options.put_bool name true) names options;
    val loaded =
      build_session directories [] "Pure"
       [(set ["export_proofs", "export_standard_proofs"], ["Pure"]),
        (set ["export_proofs", "export_standard_proofs"], ["ML_Bootstrap", "Sessions"])];
    val loaded = build_session directories loaded "TLA+" [(I, ["Constant", "Zenon"])];
  in
    (*what a new process does before it runs a theory*)
    Options.load_default ();
    init_session directories loaded;
    Isabelle_Process.init_options ()
  end;


(* command line *)

fun arguments args =
  (case args of
    [] => ()
  | "--build" :: pure_dir :: tla_dir :: rest => (build pure_dir tla_dir; arguments rest)
  | "--theory" :: file :: rest => (Thy_Info.use_thy file; writeln "((TLAPS SUCCESS))"; arguments rest)
  | arg :: _ => error ("bad argument: " ^ quote arg));

fun run () =
 (Private_Output.protocol_message_fn := (fn _ => fn _ => ());
  (arguments (CommandLine.arguments ()); OS.Process.exit OS.Process.success)
    handle exn => (Output.error_message (Runtime.exn_message exn); OS.Process.exit OS.Process.failure));

end;

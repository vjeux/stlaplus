(* Translates OCaml programs to Blood: main.exe [name=value ...] FILE

   The file says what to translate, one instruction per line; $name stands for a value from the command line.
     runtime DIR           the hand-written part, for the signatures of the C functions
     out DIR               where the files go
     path DIR              directory with .cmi files
     sources DIR           where source files are, if the compiled units do not say it
     search DIR OUT SPACE TEXT  libraries: compiled units and their sources; they are translated when something needs them.
                           They get the namespace SPACE, - for none, and the text says where they come from
     program NAME DIR      the units that follow belong to this program and go to this directory
     unit FILE.cmt [SOURCE]
     instead NAME FILE.ml FUNCTION…  this source of our own stands for the unit NAME, wherever it comes from. What is in both must have the
                           same type; the FUNCTIONs only need the same parameters
     leave_out NAME        calls of functions of this unit at the toplevel are not translated
     shift_by_63 FILE:LINE a shift by 63 that may stay, see [Lower.prim_exp]
     any_cases             matches that may not do the same as OCaml's are taken too, see [Lower.any_cases] *)

open Lower

let vars : (string, string) Hashtbl.t = Hashtbl.create 10

let expand s =
  let b = Buffer.create 100 in
  Buffer.add_substitute b (fun v -> try Hashtbl.find vars v with Not_found -> failwith ("no value for $" ^ v)) s;
  Buffer.contents b

type place = { dir : string; into : string; space : string; about : string; files : (string, string) Hashtbl.t }

let out = ref "."
let searches : place list ref = ref []
let paths : string list ref = ref []
let shorts : (string, string) Hashtbl.t = Hashtbl.create 100
let program = ref ""
let roots : string list ref = ref []
let program_dir = ref ""
let programs : (string * Program.unit_out list ref) list ref = ref []
let with_effects : string list ref = ref []

(** Functions, one for each group of functions that call each other without an end. *)
let in_circles : string list ref = ref []
let loading : (string, unit) Hashtbl.t = Hashtbl.create 100
let done_ : (string, Program.unit_out) Hashtbl.t = Hashtbl.create 100
let verbose = ref false

let find_source cmt_file (c : Cmt_format.cmt_infos) =
  match c.cmt_sourcefile with
  | None -> None
  | Some s ->
      let s = if Filename.check_suffix s ".pp.ml" then Filename.chop_suffix s ".pp.ml" ^ ".ml" else if Filename.check_suffix s ".pp.mli" then Filename.chop_suffix s ".pp.mli" ^ ".mli" else s in
      let here = Filename.concat (Filename.dirname cmt_file) (Filename.basename s) in
      let there = if Filename.is_relative s then Filename.concat c.cmt_builddir s else s in
      List.find_opt Sys.file_exists (here :: there :: List.map (fun r -> Filename.concat r s) !roots)

(** Units that a source of our own stands for. *)
let own : (string, string * string list) Hashtbl.t = Hashtbl.create 10

(** Does a library without a namespace have a module of this name? Then no other one can have it. *)
let is_root short =
  List.exists (fun p -> p.space = "" && (Hashtbl.mem p.files ("stdlib__" ^ short ^ ".cmt") || Hashtbl.mem p.files (String.uncapitalize_ascii short ^ ".cmt"))) !searches

let rec make_source ~library ~space ~dir ?source ?origin ?(about = "") file =
  let c = Load.read file in
  match Hashtbl.find_opt own c.cmt_modname with
  | Some f -> own_source ~library ~space ~dir c.cmt_modname f
  | None ->
  let uname = c.cmt_modname in
  let short = Names.short_unit uname in
  let key = space ^ "." ^ short in
  let short = match Hashtbl.find_opt shorts key with Some u when u <> uname -> uname | _ when space <> "" && is_root short -> uname | _ -> Hashtbl.replace shorts key uname; short in
  let source = match source with Some s -> Some s | None -> find_source file c in
  let text = match source with Some s -> Load.read_file s | None -> "" in
  let shown = match c.cmt_sourcefile with Some s -> s | None -> uname in
  let shown = if Filename.check_suffix shown ".pp.ml" then Filename.chop_suffix shown ".pp.ml" ^ ".ml" else shown in
  let comments = if text = "" then [||] else Load.comments_of shown text in
  {
    Load.uname; space; short; library; tree = Check.numbered c.cmt_annots; imports = List.map fst c.cmt_imports; text; comments; taken = Array.make (Array.length comments) false;
    out = Filename.concat dir (String.uncapitalize_ascii short ^ ".blood");
    origin = (match origin with Some o -> o | None -> shown) ^ (if about = "" then "" else " " ^ about);
  }

and own_source ~library ~space ~dir uname (file, others) =
  let short = Names.short_unit uname in
  Hashtbl.replace shorts (space ^ "." ^ short) uname;
  let text = Load.read_file file in
  let tree = Check.numbered (Load.typed file uname others) in
  let comments = Load.comments_of (Filename.basename file) text in
  { Load.uname; space; short; library; tree; text; comments; taken = Array.make (Array.length comments) false;
    imports = []; out = Filename.concat dir (String.uncapitalize_ascii short ^ ".blood"); origin = Filename.basename (Filename.dirname file) ^ "/" ^ Filename.basename file ^ ", which stands for a module of the original" }

let rec add_unit (src : Load.source) : Program.unit_out =
  Hashtbl.replace loading src.uname ();
  (* Units that it refers to come first. *)
  let rec go n =
    if n > 200 then failwith (src.uname ^ ": cannot be resolved");
    let first = Ir.fresh () in
    match Lower.unit_ src with
    | entries -> entries
    | exception Unknown_module m when not (Hashtbl.mem loading m) ->
        (* What was made until here belongs to nothing. *)
        for k = first to Ir.fresh () do Hashtbl.remove Ir.made k done;
        ignore (load m);
        go (n + 1)
  in
  let entries = go 0 in
  let u = { Program.src; entries; start = []; start_name = ""; program = [] } in
  Hashtbl.replace done_ src.uname u;
  Program.all := !Program.all @ [ u ];
  u

and find_tree name =
  let file = String.uncapitalize_ascii name in
  let find ext = List.find_map (fun p -> match Hashtbl.find_opt p.files (file ^ ext) with Some f -> Some (f, p) | None -> Option.map (fun f -> f, p) (Hashtbl.find_opt p.files (name ^ ext))) !searches in
  match find ".cmt" with Some x -> Some x | None -> find ".cmti"

and load name =
  match find_tree name with
  | None when Hashtbl.mem own name -> add_unit (own_source ~library:true ~space:"" ~dir:"own" name (Hashtbl.find own name))
  | None -> failwith ("no typed tree for the module " ^ name)
  | Some (f, p) ->
      if !verbose then prerr_endline ("  needs " ^ name);
      add_unit (make_source ~library:true ~space:p.space ~dir:p.into ~about:p.about f)

let () = can_load := fun name -> Hashtbl.mem own name || find_tree name <> None

let instruction l =
  let words = List.filter (( <> ) "") (String.split_on_char ' ' l) in
  match List.map expand words with
  | [] -> ()
  | "runtime" :: d :: _ -> Array.iter (fun f -> if Filename.check_suffix f ".blood" then Prims.read_runtime (Filename.concat d f)) (let a = Sys.readdir d in Array.sort compare a; a)
  | "out" :: d :: _ -> out := d
  | "sources" :: ds -> roots := !roots @ ds
  | "path" :: ds -> paths := !paths @ ds; Load.set_path !paths
  | "search" :: d :: into :: space :: about ->
      let files = Hashtbl.create 100 in
      Array.iter (fun f -> if Filename.check_suffix f ".cmt" || Filename.check_suffix f ".cmti" then Hashtbl.replace files (String.uncapitalize_ascii f) (Filename.concat d f)) (Sys.readdir d);
      searches := !searches @ [ { dir = d; into; space = (if space = "-" then "" else space); files; about = String.concat " " about } ];
      paths := !paths @ [ d ];
      Load.set_path !paths
  | "program" :: n :: d :: _ ->
      program := n;
      program_dir := d;
      programs := !programs @ [ n, ref [] ]
  | "unit" :: f :: rest ->
      let u = add_unit (make_source ~library:false ~space:!program ~dir:!program_dir ?source:(match rest with s :: _ -> Some s | [] -> None) ?origin:(match rest with _ :: o :: _ -> Some o | _ -> None) f) in
      let l = List.assoc !program !programs in
      l := !l @ [ u ]
  | "instead" :: n :: f :: others -> Hashtbl.replace own n (f, others)
  | "effects" :: _ -> with_effects := !program :: !with_effects
  | "circle" :: ns -> in_circles := !in_circles @ ns
  | "shift_by_63" :: place :: _ -> Hashtbl.replace Lower.known_shifts place ()
  | "any_cases" :: _ -> Lower.any_cases := true
  | "leave_out" :: ns -> List.iter (fun n -> Hashtbl.replace left_out n (ref 0); Hashtbl.replace Compiler.without n ()) ns
  | w :: _ -> failwith ("unknown instruction " ^ w)

(** Finds the functions that run in circles: the lexers, which read as much as there is, and what the instructions name. *)
let circles live =
  let left = ref !in_circles in
  List.iter
    (fun (l : Ir.fn list) ->
      let named, others = List.partition (fun n -> List.exists (fun (f : Ir.fn) -> f.fname = n) l) !left in
      left := others;
      let lexer = List.exists (fun (f : Ir.fn) -> String.starts_with ~prefix:"__ocaml_lex_" (Emit.last_part f.fname)) l in
      let text = String.concat " " (List.map (fun (f : Ir.fn) -> f.fname) l) in
      let fits (f : Ir.fn) = f.ret = Ir.V && List.for_all (fun (v : Ir.var) -> v.vrepr <> Ir.F) (f.params @ f.free) && List.length (f.params @ f.free) <= 8 in
      if (named <> [] || lexer) && List.for_all fits l then begin
        let l = List.sort (fun (a : Ir.fn) (b : Ir.fn) -> compare (a.floc.loc_start.pos_cnum, a.fid) (b.floc.loc_start.pos_cnum, b.fid)) l in
        let g = { Ir.members = l; finish = (List.hd l).fname ^ "_finish" } in
        List.iter (fun (f : Ir.fn) -> f.group <- Some g) l
      end
      else if named <> [] then failwith ("these functions call each other, but not in a way that can become a circle: " ^ text)
      else if !verbose then prerr_endline ("  these need the stack for calls that are jumps in OCaml: " ^ text))
    (Analyze.circles live);
  if !left <> [] then failwith ("no circle of functions with " ^ String.concat " " !left)

let main () =
  let file = ref "" in
  Array.iteri
    (fun i a ->
      if i > 0 then
        if a = "-v" then verbose := true
        else match String.index_opt a '=' with Some k -> Hashtbl.replace vars (String.sub a 0 k) (String.sub a (k + 1) (String.length a - k - 1)) | None -> file := a)
    Sys.argv;
  Option.iter (fun f -> Check.cover := f) (Hashtbl.find_opt vars "cover");
  Clflags.native_code := true;
  let constants = Data.constants () in
  let time = Sys.time () in
  let phase s = if !verbose then Printf.eprintf "%6.2f s  %s\n%!" (Sys.time () -. time) s in
  In_channel.with_open_bin !file (fun ic ->
      let n = ref 0 in
      try
        while true do
          incr n;
          match In_channel.input_line ic with
          | None -> raise Exit
          | Some l when String.trim l = "" || (String.trim l).[0] = '#' -> ()
          | Some l -> instruction l
        done
      with Exit -> ());
  phase "read";
  let us = !Program.all in
  List.iter Program.start_functions us;
  let fns = List.concat_map (fun u -> Program.functions u) us in
  let starts = List.concat_map (fun u -> List.concat_map (fun (e : entry) -> e.fns) u.Program.entries) us in
  let every = List.sort_uniq (fun (a : Ir.fn) b -> compare a.fid b.fid) (fns @ starts) in
  Ir.lowering := false;
  Check.start every;
  let fixed = List.concat_map (fun u -> List.filter_map (fun (e : entry) -> match e.item with Constant (_, x) -> Some x | _ -> None) u.Program.entries) us in
  Check.made_nowhere fixed;
  Check.compare_nodes fixed;
  Check.compare_places every;
  let all = Hashtbl.create 10000 in
  List.iter
    (fun u -> match u.Program.src.Load.tree with Cmt_format.Implementation t -> Hashtbl.iter (Hashtbl.replace all) (Compiler.texts (Compiler.code ~imports:u.Program.src.Load.imports u.Program.src.Load.uname t)) | _ -> ())
    us;
  Check.all_texts := all;
  List.iter
    (fun u ->
      match u.Program.src.Load.tree with
      | Cmt_format.Implementation t ->
          let own = Program.functions u @ List.concat_map (fun (e : entry) -> e.fns) u.Program.entries in
          let fixed = List.filter_map (fun (e : entry) -> match e.item with Constant (_, x) | Global (_, x) | Effect (_, x) -> Some x | _ -> None) u.Program.entries in
          let exceptions = List.filter_map (fun (e : entry) -> match e.item with Exn d -> Some d.Ir.xtext | _ -> None) u.Program.entries in
          Check.compare_code ~imports:u.Program.src.Load.imports u.Program.src.Load.uname t ~literals:Probe.literals ~exceptions (List.map (fun (f : Ir.fn) -> f.body) own @ fixed)
      | _ -> ())
    us;
  Analyze.clean_all every;
  phase "cleaned";
  let started = Program.reach (List.map fst !programs) in
  if !verbose then List.iter (fun (p, l) -> List.iter (fun u -> prerr_endline ("  linked " ^ p ^ " " ^ u.Program.src.Load.uname)) l) started;
  let live = List.filter (fun (f : Ir.fn) -> f.live) every in
  Analyze.lift live;
  phase "lifted";
  Program.classes live;
  (* What stood in a handler that is gone now may be a literal, or never return, or need less variables of outer functions. *)
  let rec effects () = Analyze.effects live; if Analyze.handlers_away live then (Analyze.clean_all live; Analyze.lift live; effects ()) in
  effects ();
  Analyze.guards_that_change ~refuse:Lower.refuse !Lower.asked_guards;
  Lower.stop_if_refused ();
  phase "effects";
  (* What a program runs when it starts stays as it is: nothing takes its value. *)
  let at_start = Hashtbl.create 1000 in
  List.iter (fun u -> List.iter (fun (f : Ir.fn) -> Hashtbl.replace at_start f.fid ()) u.Program.start) us;
  let l = Analyze.words ~keep:at_start live in
  if !verbose then Printf.eprintf "%d functions give a word, so that a call at their end can be a jump\n" (List.length l);
  circles live;
  let l = Analyze.recursive live in
  (* They look at the stack, for which they need the system. *)
  List.iter (fun (f : Ir.fn) -> f.deep <- true; if f.feff.gc && f.feff.fail then f.feff <- { f.feff with os = true }) l;
  Analyze.effects live;
  if !verbose then begin
    let n p = List.length (List.filter p l) in
    Printf.eprintf "%d functions can call themselves; %d can collect and fail, %d can collect and not fail, %d only fail, %d neither\n" (List.length l)
      (n (fun f -> f.feff.gc && f.feff.fail)) (n (fun f -> f.feff.gc && not f.feff.fail)) (n (fun f -> f.feff.fail && not f.feff.gc)) (n (fun f -> not (f.feff.fail || f.feff.gc)));
    List.iter (fun (f : Ir.fn) -> if f.feff.gc && not f.feff.fail then Printf.eprintf "    cannot fail: %s\n" f.fname else if not f.feff.gc then Printf.eprintf "    cannot collect: %s%s\n" f.fname (if f.feff.fail then ", fails" else "")) l
  end;
  List.iter Analyze.roots live;
  phase "roots";
  Program.number live;
  Check.order live;
  Check.targets live;
  phase "order";
  (* Constants that something uses. *)
  let named = Hashtbl.create 1000 in
  List.iter (fun (f : Ir.fn) -> Analyze.iter_exp (fun e -> match e.d with Named (n, _) -> Hashtbl.replace named n () | _ -> ()) f.body) live;
  (* Places for toplevel values. *)
  let slot = ref 0 in
  let place (g : Ir.glob) = g.gslot <- !slot; incr slot in
  List.iter (fun u -> List.iter (fun (e : entry) -> match e.item, List.rev e.fns with Global (g, _), f :: _ when f.live -> place g | Slots l, _ -> List.iter place l | _ -> ()) u.Program.entries) us;
  List.iter
    (fun u ->
      let has = List.exists (fun (e : entry) -> match e.item with Function f -> f.live | Global _ | Effect _ | Exn _ -> List.exists (fun (f : Ir.fn) -> f.live) e.fns | Constant (n, _) -> Hashtbl.mem named n || not u.Program.src.Load.library | Slots _ -> true | Lines l -> l <> [] && not u.Program.src.Load.library) u.Program.entries in
      if has || List.exists (fun (e : entry) -> match e.item with Lines l -> l <> [] | _ -> false) u.Program.entries then Program.unit_file !out u)
    us;
  phase "written";
  Program.write_file (Filename.concat !out "gen/apply.blood") (Program.apply_file ());
  if !Check.cover <> "" then begin
    let words, text = Check.cover_file !slot in
    slot := !slot + words;
    Program.write_file (Filename.concat !out "gen/cover.blood") text
  end;
  Program.write_file (Filename.concat !out "gen/data.blood")
    (Printf.sprintf "// Data that exists before the program starts. Written by the translator; the runtime reads it in [start.blood].\n\n%spub const GLOBALS: u64 = %d\npub const DATA_END: u64 = %d\n/// The memory up to there. Blood wants a number as the length of an array.\npub struct Image { pub words: [u64; %d] }\npub const Image.EMPTY: Image = Image { words: [0; %d] }\npub const DATA: str = %s\n" constants !slot !Data.next !Data.next !Data.next (Text.quote (Buffer.contents Data.text)));
  let b = Buffer.create 1000 in
  Buffer.add_string b "// The programs, and what each of them runs when it starts. Written by the translator.\n\n";
  Buffer.add_string b "pub fn run_program(name: [u8], vm: VM, sp: u64) -> bool needs { Os } fails { Ex } {\n";
  List.iter
    (fun (n, _) ->
      Buffer.add_string b (Printf.sprintf "    if name == b\"%s\" {\n" n);
      List.iter
        (fun u ->
          if u.Program.start_name <> "" then begin
            let l = List.filter (fun (f : Ir.fn) -> f.live) u.Program.start in
            let fails = List.exists (fun (f : Ir.fn) -> f.feff.fail) l in
            Buffer.add_string b (Printf.sprintf "        %s(vm, sp)%s\n" u.Program.start_name (if fails then "?" else ""))
          end)
        (List.assoc n started);
      Buffer.add_string b "        return true\n    }\n")
    !programs;
  Buffer.add_string b "    false\n}\n";
  Buffer.add_string b (Printf.sprintf "pub const PROGRAMS: [str; %d] = [%s]\n" (List.length !programs) (String.concat ", " (List.map (fun (n, _) -> Printf.sprintf "\"%s\"" n) !programs)));
  Buffer.add_string b (Printf.sprintf "/// Programs that perform effects.\npub fn uses_fibers(name: [u8]) -> bool { %s }\n" (match !with_effects with [] -> "false" | l -> String.concat " || " (List.map (fun n -> Printf.sprintf "name == b\"%s\"" n) (List.rev l))));
  Buffer.add_string b "// Numbers of the polymorphic variants.\n";
  List.iter (fun (n, k) -> Buffer.add_string b (Printf.sprintf "pub const Q.%s: i64 = %d\n" n k)) (List.sort_uniq compare (Hashtbl.fold (fun n k l -> (n, k) :: l) Lower.variants []));
  let places p title table base =
    let l = Hashtbl.fold (fun n k l -> (n, k) :: l) table [] in
    if l <> [] then Buffer.add_string b title;
    List.iter (fun (n, k) -> Buffer.add_string b (Printf.sprintf "pub const %s.%s: u64 = %d\n" p (Names.ident n) (base + k))) (List.sort compare l)
  in
  places "M" "// Places of the methods in the tables of the classes.\n" Program.methods 0;
  places "I" "// Places of the instance variables in the objects.\n" Program.variables 2;
  Program.write_file (Filename.concat !out "gen/programs.blood") (Buffer.contents b);
  Check.finish ~verbose:!verbose;
  let missing = List.sort compare (Hashtbl.fold (fun k () l -> k :: l) Emit.missing []) in
  if missing <> [] then prerr_endline ("not in the runtime: " ^ String.concat " " missing);
  Hashtbl.iter (fun n k -> if !k > 0 then Printf.eprintf "left out: %d calls of %s\n" !k n) left_out;
  if !verbose then prerr_endline ("labels and constructors without a name: " ^ String.concat " " (List.sort compare (Hashtbl.fold (fun n k l -> Printf.sprintf "%s(%d)" n !k :: l) Lower.unnamed [])));
  phase "done"

(** What the compiler's own library complains about is shown as the compiler shows it. *)
let () = try main () with e when Location.error_of_exn e <> None -> Location.report_exception Format.err_formatter e; exit 2

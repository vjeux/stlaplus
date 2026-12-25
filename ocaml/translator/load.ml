(* Reads the typed trees that the compiler left in .cmt and .cmti files. *)

open Cmt_format

type source = {
  uname : string;  (** full name of the compilation unit, [Stdlib__List] *)
  space : string;  (** namespace of the program, empty for libraries *)
  short : string;  (** name in Blood, [List] *)
  out : string;  (** the file to write *)
  origin : string;  (** the source file, as the header names it *)
  library : bool;  (** only what the programs use is written *)
  tree : binary_annots;
  imports : string list;  (** the units that the compiler had read when it was done with this one *)
  text : string;  (** the source *)
  comments : (string * Location.t) array;
  taken : bool array;  (** comments that were written *)
}

let read file =
  match Cmt_format.read file with
  | _, Some c -> c
  | _ -> failwith (file ^ " has no typed tree")
  | exception e -> failwith (file ^ ": " ^ Printexc.to_string e)

let envs : (Env.summary, Env.t) Hashtbl.t = Hashtbl.create 1000

(** The environments in the files are only outlines. *)
let env e =
  try Envaux.env_of_only_summary e
  with Envaux.Error (Envaux.Module_not_found p) -> failwith ("no directory in programs.txt has the module " ^ Path.name p)

let set_path dirs =
  Load_path.init ~auto_include:Load_path.no_auto_include ~visible:dirs ~hidden:[];
  Env.reset_cache ();
  Envaux.reset_cache ();
  Hashtbl.reset envs

let read_file f = In_channel.with_open_bin f In_channel.input_all

(** The unit that the compiler is at: it does not find a module with the name of that one, and remembers that it did not. *)
let at name = Env.set_current_unit (Unit_info.make ~check_modname:false ~source_file:(name ^ ".ml") Unit_info.Impl name)

(** The programs were compiled with the real module, and a call passes what that one wants. So everything that is in both, a file of our own and
    the module that it stands for, must have the same type. Only a type that the real module hides, or that is another name there, can be
    anything here: the programs cannot look into it. Of the functions in [others] only the parameters are compared. *)
let same_types file uname others (own : Types.signature) =
  let rec parameters t = match Types.get_desc (Ctype.expand_head Env.initial t) with Types.Tarrow (l, _, r, _) -> l :: parameters r | _ -> [] in
  let has (l : Types.signature) (x : Types.signature_item) =
    let name = Ident.name (Types.signature_item_id x) in
    List.find_opt (fun (y : Types.signature_item) ->
      Ident.name (Types.signature_item_id y) = name
      && match x, y with
         | Sig_value _, Sig_value _ | Sig_type _, Sig_type _ | Sig_typext _, Sig_typext _ | Sig_module _, Sig_module _ | Sig_modtype _, Sig_modtype _ -> true
         | _ -> false) l in
  let compared = ref 0 in
  let rec signature_of = function
    | Types.Mty_signature s -> Some s
    | Mty_alias p -> signature_of (Env.find_module p Env.initial).md_type
    | Mty_ident p -> signature_of (Env.find_modtype_expansion p Env.initial)
    | Mty_functor _ -> None in
  let rec both own original =
    List.filter_map (fun (x : Types.signature_item) ->
      match x, has own x with
      | _, None -> None
      | Sig_module (id, p, md, r, v), Some (Sig_module (_, _, mine, _, _)) when signature_of md.md_type <> None && signature_of mine.md_type <> None ->
          Some (Types.Sig_module (id, p, { md with md_type = Mty_signature (both (Option.get (signature_of mine.md_type)) (Option.get (signature_of md.md_type))) }, r, v))
      | Sig_type (id, ({ type_kind = Type_abstract _; _ } as d), r, v), Some (Sig_type (_, mine, _, _)) ->
          if List.compare_lengths d.type_params mine.type_params <> 0 then failwith (file ^ ": the type " ^ Ident.name id ^ " has another number of parameters than in " ^ uname);
          Some (Types.Sig_type (id, mine, r, v))
      | Sig_value (id, d, _), Some (Sig_value (_, mine, _)) when List.mem (Ident.name id) others ->
          if parameters d.val_type <> parameters mine.val_type then failwith (file ^ ": " ^ Ident.name id ^ " has other parameters than in " ^ uname);
          incr compared;
          None
      | _ -> incr compared; Some x) original in
  let original = (Cmi_format.read_cmi (Load_path.find_normalized (uname ^ ".cmi"))).cmi_sign in
  match Includemod.signatures Env.initial ~mark:false own (both own original) with
  | _ -> if !compared = 0 then failwith (file ^ " has nothing that " ^ uname ^ " has")
  | exception e -> Location.report_exception Format.err_formatter e; failwith (file ^ " has other types than " ^ uname)

(** Types a source file of our own, which stands for a unit of the original. *)
let typed file uname others =
  let b = Lexing.from_string (read_file file) in
  Location.init b (Filename.basename file);
  let ast = Parse.implementation b in
  Clflags.dont_write_files := true;
  Clflags.nopervasives := false;
  let info = Unit_info.make ~check_modname:false ~source_file:file Unit_info.Impl (Filename.concat (Filename.dirname file) (String.uncapitalize_ascii uname)) in
  Env.set_current_unit info;
  match Typemod.type_implementation info (Typemod.initial_env ~loc:Location.none ~initially_opened_module:(Some "Stdlib") ~open_implicit_modules:[]) ast with
  | t -> at "Nothing"; same_types file uname others t.structure.str_type; Implementation t.structure
  | exception e -> Location.report_exception Format.err_formatter e; failwith (file ^ " cannot be typed")

(** The comments of a source file. The compiler does not keep them if a preprocessor ran. *)
let comments_of name text =
  let b = Lexing.from_string text in
  Location.init b name;
  Lexer.init ();
  (try while Lexer.token b <> Parser.EOF do () done with _ -> ());
  Array.of_list (Lexer.comments ())

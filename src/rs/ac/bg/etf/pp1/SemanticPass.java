package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;

import java.security.cert.TrustAnchor;

import org.apache.log4j.Logger;

import java_cup.internal_error;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
public class SemanticPass extends VisitorAdaptor {
	// Init
	boolean errorDetected = false;
	Logger log = Logger.getLogger(getClass());

	public void report_error(String message, SyntaxNode info) {
		errorDetected = true;
		StringBuilder msg = new StringBuilder(message);
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.error(msg.toString());
	}

	public void report_info(String message, SyntaxNode info) {
		StringBuilder msg = new StringBuilder(message); 
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.info(msg.toString());
	}
	
	
	public boolean passed() {
		return !errorDetected;
	}
	
	// Semantic Pass
	private Struct boolTypeSt = Tab.find("bool").getType();
	
	private boolean mainFound = false;
	// ================================== Program ================================== 
	private Obj currProgramObj;
	
	@Override
	public void visit(ProgramName programName) {
		currProgramObj = Tab.insert(Obj.Prog, programName.getName(), Tab.noType);
		Tab.openScope();
			
	}
	
	@Override
	public void visit(Program program) {

		Tab.chainLocalSymbols(currProgramObj);
		Tab.closeScope();
		currProgramObj = null;
		if(!mainFound) {
			report_error("Ne postoji main funkcija", program);
		}
	}
	// ================================== Type ================================== 
	private Struct currTypeSt;
	
	@Override
	public void visit(Type type) {
		Obj typeObj = Tab.find(type.getType()); // probam da nadjem tip
		// tip ne postoji
		if(typeObj == Tab.noObj) {
			report_error("Nepostojeci tip: " + type.getType(), type);
			currTypeSt = Tab.noType;
		}
		// obj cvor postoji ali nije kind Type, vec je npr Prog
		else if(typeObj.getKind() != Obj.Type) { 
			report_error("Neispravan tip: " + type.getType(), type);
			currTypeSt = Tab.noType;
		}else {
			currTypeSt = typeObj.getType(); // dohvatam strukturni cvor
		}
			
	}
	
	
	// ================================== ConstDecl ================================== 	
	private int currConstVal;
	private Struct currConstTypeSt;
	
	@Override
	public void visit(ConstDeclDecl constDeclDecl) {
		Obj constObj = Tab.find(constDeclDecl.getName()); // probam da nadjem deklaraciju u universe
		// deklaracija vec postoji
		if(constObj != Tab.noObj) {
			report_error("Dvostruka definicija simbola kod konstante: "+constDeclDecl.getName(), constDeclDecl);
			return;
		}
		// int <= bool, char
		if(!currConstTypeSt.assignableTo(currTypeSt)) {
			report_error("Neispravna dodela konstanti: "+constDeclDecl.getName(), constDeclDecl);
			return;
		}
		constObj = Tab.insert(Obj.Con, constDeclDecl.getName(), currTypeSt);
		constObj.setAdr(currConstVal);
	}
	

	@Override
	public void visit(ConstVal_Number constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = Tab.intType;
	}
	
	@Override
	public void visit(ConstVal_Char constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = Tab.charType;
	}
	
	@Override
	public void visit(ConstVal_Bool constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = boolTypeSt;
	}
	
	// ================================== VarDecl ================================== 		

	@Override
	public void visit(VarDeclDecl_Ident varDecl_Ident) {
		if(currMethObj == null) {
			// pretrazi ceo universe
			if(Tab.find(varDecl_Ident.getName()) != Tab.noObj) {
				report_error("Dvostruka deklaracija simbola kod globalne varijable: " + varDecl_Ident.getName(), varDecl_Ident);
				return;
			}
			Tab.insert(Obj.Var, varDecl_Ident.getName(), currTypeSt);
		}else {
			// pretrazi samo lokalni scope
			if(Tab.currentScope().findSymbol(varDecl_Ident.getName()) != null) {
				report_error("Dvostruka deklaracija simbola kod lokalne varijable: " + varDecl_Ident.getName(), varDecl_Ident);
				return;
			}
			Obj o = Tab.insert(Obj.Var, varDecl_Ident.getName(), currTypeSt);
			o.setFpPos(0);
		}
		
			
	}
	
	@Override
	public void visit(VarDeclDecl_Array varDecl_Array) {
		if(currMethObj == null) {
			// pretrazi ceo universe
			if(Tab.find(varDecl_Array.getName()) != Tab.noObj) {
				report_error("Dvostruka deklaracija simbola kod globalne varijable: " + varDecl_Array.getName(), varDecl_Array);
				return;
			}
			Tab.insert(Obj.Var, varDecl_Array.getName(), new Struct(Struct.Array, currTypeSt));
		}else {
			// pretrazi samo lokalni scope
			if(Tab.currentScope().findSymbol(varDecl_Array.getName()) != null) {
				report_error("Dvostruka deklaracija simbola kod lokalne varijable: " + varDecl_Array.getName(), varDecl_Array);
				return;
			}
			Obj o = Tab.insert(Obj.Var, varDecl_Array.getName(), new Struct(Struct.Array, currTypeSt));
			o.setFpPos(0);
		}

		
			
	}
	
	// ================================== MethodDecl ================================== 
	private Obj currMethObj;
	private int currMethFormalParamCnt;
	
	@Override
	public void visit(MethodDeclRetName_T meth) {

		Obj methObj = Tab.find(meth.getName());
		if(methObj != Tab.noObj) {
			report_error("Dvostruka definicija metode: " + meth.getName(), meth);
			return;
		}
		
		if(meth.getName().equals("main")) {
			report_error("Funkcija main ima nevalidan povratni tip", meth);
			return;
		}
			
		
		currMethFormalParamCnt = 0;
		currMethObj = Tab.insert(Obj.Meth, meth.getName(), currTypeSt);
		Tab.openScope();
	}
	
	@Override
	public void visit(MethodDeclRetName_V meth) {
	
		Obj methObj = Tab.find(meth.getName());
		if(methObj != Tab.noObj) {
			report_error("Dvostruka definicija metode: " + meth.getName(), meth);
			return;
		}
		
		if(meth.getName().equals("main")) 
			mainFound = true;
		
		currMethFormalParamCnt = 0;
		currMethObj = Tab.insert(Obj.Meth, meth.getName(), Tab.noType);
		Tab.openScope();	
	}
	
	@Override
	public void visit(MethodDecl methDecl) {
		
		currMethObj.setLevel(currMethFormalParamCnt);
		Tab.chainLocalSymbols(currMethObj);
		Tab.closeScope();
		currMethObj = null;
	}
	
	// ================================== FormParamDecl ================================== 
	
	@Override
	public void visit(FormParamDecl_Ident decl) {
		if(currMethObj.getName().equals("main")) {
			report_error("Funkcija main ne sme imati formalne parametre", decl);
			return;
		}
		currMethFormalParamCnt++;
		// pretrazi samo lokalni scope
		if(Tab.currentScope().findSymbol(decl.getName()) != null) {
			report_error("Dvostruka deklaracija simbola kod formalnog parametra: " + decl.getName(), decl);
			return;
		}
		Obj o = Tab.insert(Obj.Var, decl.getName(), currTypeSt);
		o.setFpPos(1);
	}
	
	@Override
	public void visit(FormParamDecl_Array decl) {
		if(currMethObj.getName().equals("main")) {
			report_error("Funkcija main ne sme imati formalne parametre", decl);
			return;
		}
		currMethFormalParamCnt++;
		// pretrazi samo lokalni scope
		if(Tab.currentScope().findSymbol(decl.getName()) != null) {
			report_error("Dvostruka deklaracija simbola kod formalnog parametra: " + decl.getName(), decl);
			return;
		}
		Obj o = Tab.insert(Obj.Var, decl.getName(), new Struct(Struct.Array, currTypeSt));
		o.setFpPos(1);
		
	}
	
	// ================================== EnumDecl ================================== 
	
	private Struct currEnumSt;
	private int currEnumVal;
	
	@Override
	public void visit(EnumDeclName enumStart) {
		if(Tab.find(enumStart.getName()) != Tab.noObj) {
			report_error("Dvostruka definicija simbola kod nabrajanja: " + enumStart.getName(), enumStart);
			return;
		}
		
		currEnumVal = 0;
		
		currEnumSt =  new Struct(Struct.Enum);
		Tab.insert(Obj.Type, enumStart.getName(), currEnumSt);
		Tab.openScope();
		
	}
	
	@Override
	public void visit(EnumDecl enumEnd) {

		Tab.chainLocalSymbols(currEnumSt); // chain membere
		Tab.closeScope();
		currEnumSt = null;
	}
	
	@Override
	public void visit(EnumValue_Ident ident) {
		if(Tab.currentScope().findSymbol(ident.getName()) != null) {
			report_error("Dvostruka definicija simbola: " + ident.getName(), ident);
			return;
		}
		Obj o = Tab.insert(Obj.Con, ident.getName(), Tab.intType);
		o.setAdr(currEnumVal++);
		
	}
	
	@Override
	public void visit(EnumValue_IdentEqNum ident) {
		if(Tab.currentScope().findSymbol(ident.getName()) != null) {
			report_error("Dvostruka definicija simbola: " + ident.getName(), ident);
			return;
		}
		currEnumVal = ident.getValue();
		Obj o = Tab.insert(Obj.Con, ident.getName(), Tab.intType);
		o.setAdr(currEnumVal++);
		
	}
	
	
	// ================================== DesignatorStatement ================================== 
	
	// ================================== DesignatorStmt_Assign ================================== 
	@Override
	public void visit(DesignatorStmt_Assign dsAssign) {
		Obj o = dsAssign.getDesignator().obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip kome se dodeljuje: " + o.getName(), dsAssign);
			return;
		}
	}
	
	
	// ================================== DesignatorStmt_Inc ================================== 
	@Override
	public void visit(DesignatorStmt_Inc dsInc) {
		Obj o = dsInc.getDesignator().obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip koji se inkrementira: " + o.getName(), dsInc);
			return;
		}
		
		if(o.getType() != Tab.intType) {
			report_error("Samo tip int sme da se inkrementira: " + o.getName(), dsInc);
			return;
		}
	}
	
	// ================================== DesignatorStmt_Dec ================================== 
	@Override
	public void visit(DesignatorStmt_Dec dsDec) {
		Obj o = dsDec.getDesignator().obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip koji se dekrementira: " + o.getName(), dsDec);
			return;
		}	
		
		if(o.getType() != Tab.intType) {
			report_error("Samo tip int sme da se dekrementira: " + o.getName(), dsDec);
			return;
		}
	}
		
	// ================================== DesignatorStmt_Call ================================== 
	@Override
	public void visit(DesignatorStmt_Call dsCAll) {
		Obj o = dsCAll.getDesignator().obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Meth) {
			report_error("Simbol mora biti globalna funkcija glavnog programa: " + o.getName(), dsCAll);
			return;
		}	
		
	}
	// ================================== Designator ================================== 
	
	
	// ================================== Designator_Ident ================================== 
	// u polje obj ubacim tip designatora, nadklase ce proveravati konteksne uslove
	@Override
	public void visit(Designator_Ident designator) {
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		// 
		designator.obj = o;

		
	}
	
	
	// ================================== Designator_Array ================================== 
	@Override
	public void visit(Designator_Array designator) {
		Obj o = designator.getDesignatorArrayName().obj;
		
		if(o == Tab.noObj) {
			designator.obj = Tab.noObj;
			return;
		}
		// sigurno je nizovskog tipa
		
//		else if(!designator_elem.getExpr().struct.equals(Tab.intType)) {
//			report_error("Indeksiranje sa ne int vrednosti. [Designator_elem]", designator_elem);
//			designator_elem.obj = Tab.noObj;
//		}
		
		// obj je sad elem tj pristup nizu, struct mu je npr int
		designator.obj = new Obj(Obj.Elem, o.getName() + "[?]", o.getType().getElemType());


	}
	
	@Override
	public void visit(DesignatorArrayName designator) {
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol nije nizovskog tipa: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		designator.obj = o;

	}
	
	// ================================== Designator_IdentDotIdent ================================== 
	@Override
	public void visit(Designator_IdentDotIdent designator) {
		Obj o = Tab.find(designator.getName());
		
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog nabrajanja: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		
		if(o.getKind() != Obj.Type || o.getType().getKind() != Struct.Enum) {
			report_error("Simbol nije tipa nabrajanja: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		
		for(Obj field: o.getType().getMembers()) {
			if(field.getName().equals(designator.getField())) {
				designator.obj = field;
				return;
			}
		}
		report_error("Simbol: " + designator.getField() + " ne postoji u nabrajanju: " + designator.getName(), designator);
	}
	
	
	// ================================== Designator_Length ================================== 
	@Override
	public void visit(Designator_Length designator) { 
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol, cija se duzina dohvata, nije nizovskog tipa: " + designator.getName(), designator);
			designator.obj = Tab.noObj;
			return;
		}
		designator.obj = o;
	}
	

}

package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;
import org.apache.log4j.Logger;

import java_cup.internal_error;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
import rs.etf.pp1.mj.runtime.Code;

public class CodeGenerator extends VisitorAdaptor {
	private int mainPc = 0;

	public int getMainPc() {
		return mainPc;
	}

	// ================================== MethodDecl ================================== 

	@Override
	public void visit(MethodDeclRetName_T meth) {
		int b1 = meth.obj.getLevel(), b2 = meth.obj.getLocalSymbols().size();
		
		Code.put(Code.enter);	Code.put(b1);	Code.put(b2);
	}

	@Override
	public void visit(MethodDeclRetName_V meth) {
		int b1 = meth.obj.getLevel(), b2 = meth.obj.getLocalSymbols().size();
		
		Code.put(Code.enter);	Code.put(b1);	Code.put(b2);
	}
	
	@Override
	public void visit(MethodDecl methDecl) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}

	// ================================== Statements ================================== 
	
	// ================================== Statement_Print ==================================
	@Override
	public void visit(Statement_Print stm) {
		int width = 0;
		if(stm.getOptionalPrintParam() instanceof OptionalPrintParam_Exist) {
			width = ((OptionalPrintParam_Exist)(stm.getOptionalPrintParam())).getVal();
		}
		
		// val na exprStack
		Code.loadConst(width);
		if(stm.getExpr().node.struct.equals(Tab.charType)) 
			Code.put(Code.bprint);
		else
			Code.put(Code.print);	
	}
	
	// ================================== Expr ==================================

	// ================================== AddopTerms ================================== 
	@Override 
	public void visit(AddopTermsList term) {
		// val1, val2 na exprStack
		if(term.getAddop() instanceof Addop_Plus) 
			Code.put(Code.add);
		else if (term.getAddop() instanceof Addop_Minus) 
			Code.put(Code.sub);
		else 
			System.err.println("Greska [AddopTermsList]");
	}
	
	// ================================== MulopFactors ==================================
	@Override 
	public void visit(MulopFactorsList fact) {
		// val1, val2 na exprStack
		if(fact.getMulop() instanceof Mulop_Div) 
			Code.put(Code.div);
		else if (fact.getMulop() instanceof Mulop_Mod) 
			Code.put(Code.rem);
		else if(fact.getMulop() instanceof Mulop_Mul)
			Code.put(Code.mul);
		else 
			System.err.println("Greska [MulopFactorsList]");
	}
	
	// ================================== Factor ==================================
	@Override
	public void visit(Factors_Num fact) {
		Code.loadConst(fact.getN1());
	}
	
	@Override
	public void visit(Factors_Char fact) {
		Code.loadConst(fact.getC1());
	}
	
	@Override
	public void visit(Factors_Bool fact) {
		Code.loadConst(fact.getB1());
	}
	
	@Override
	public void visit(Factors_Designator fact) {
		Code.load(fact.getDesignator().node.obj);
	}
}

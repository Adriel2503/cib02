package com.soundboxd.view;

import com.soundboxd.model.Album;
import com.soundboxd.model.Usuario;
import com.soundboxd.security.AuthService;
import com.soundboxd.service.CatalogoService;
import com.soundboxd.service.CatalogoServiceImpl;
import com.soundboxd.service.ListaService;
import com.soundboxd.service.ListaServiceImpl;
import com.soundboxd.service.ModeracionService;
import com.soundboxd.service.ResenaService;
import com.soundboxd.service.ResenaServiceImpl;
import com.soundboxd.service.SocialService;
import com.soundboxd.service.SocialServiceImpl;


import java.util.List;

/**
 * Único lugar donde se crean los servicios que usan los controladores.
 * Todos son los servicios REALES (contra SQL Server), incluida la moderación (ModeracionService).
 * Los servicios falsos de view/falso quedan solo para sus pruebas (ServiciosFalsosTest).
 */
public final class Servicios {

    private static final AuthService AUTH = new AuthService();
    private static final CatalogoService CATALOGO = new CatalogoServiceImpl();
    private static final ResenaService RESENAS = new ResenaServiceImpl();
    private static final ListaService LISTAS = new ListaServiceImpl();
    private static final SocialService SOCIAL = new SocialServiceImpl();
    private static final ModeracionService MODERACION = new ModeracionService();

    private Servicios() { }

    public static AuthService auth() { return AUTH; }

    public static CatalogoService catalogo() { return CATALOGO; }

    public static ResenaService resenas() { return RESENAS; }

    public static ListaService listas() { return LISTAS; }

    public static SocialService social() { return SOCIAL; }

    public static ModeracionService moderacion() { return MODERACION; }
}

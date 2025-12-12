package com.fas.project.controller;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.fas.project.dto.entrenamiento.EntrenamientoDTO;
import com.fas.project.model.Lider;
import com.fas.project.model.User;
import com.fas.project.service.CategoriaService;
import com.fas.project.service.EntrenamientoService;
import com.fas.project.service.UserService;
import com.fas.project.repository.UbicacionRepository;

@Controller
@RequestMapping("/entrenamientos")
public class VistaEntrenamientoController {

    private final EntrenamientoService entrenamientoService;
    private final CategoriaService categoriaService;
    private final UserService userService;
    private final UbicacionRepository ubicacionRepository;
    private final com.fas.project.security.SecurityService securityService;

    public VistaEntrenamientoController(EntrenamientoService entrenamientoService,
            CategoriaService categoriaService,
            UserService userService,
            UbicacionRepository ubicacionRepository,
            com.fas.project.security.SecurityService securityService) {
        this.entrenamientoService = entrenamientoService;
        this.categoriaService = categoriaService;
        this.userService = userService;
        this.ubicacionRepository = ubicacionRepository;
        this.securityService = securityService;
    }

    // ================================================================
    // OBTENER USUARIO ACTUAL
    // ================================================================
    private User getUsuarioActual() {
        String email = securityService.getCurrentUserEmail();
        return userService.findByEmail(email);
    }

    // ================================================================
    // LISTAR ENTRENAMIENTOS
    // ================================================================
    @GetMapping("/listar")
    public String listarEntrenamientos(Model model) {

        User usuario = getUsuarioActual();
        Integer idEscuela = null;
        boolean canEdit = false;
        boolean isLider = false;

        if (usuario instanceof Lider lider) {
            isLider = true;
            if (lider.getEscuela() != null) {
                idEscuela = lider.getEscuela().getIdEscuela();
                canEdit = true;
            } else {
                model.addAttribute("warning", "Debes crear o unirte a una escuela para gestionar entrenamientos.");
            }
        } else if (usuario instanceof com.fas.project.model.Jugador jugador) {
            isLider = false;
            if (jugador.getEscuela() != null) {
                idEscuela = jugador.getEscuela().getIdEscuela();
                canEdit = false;
            } else {
                model.addAttribute("warning", "No perteneces a una escuela.");
            }
        } else {
            // Admin o otro rol
            // Si es Admin podria ver todo? Por ahora restringimos.
            isLider = false; // Admin no usa sidebarLider necesariamente, pero manejemoslo simple.
            model.addAttribute("warning", "Rol no autorizado para ver entrenamientos personales.");
        }

        if (idEscuela != null) {
            model.addAttribute("entrenamientos",
                    entrenamientoService.filtrar(null, null, null, idEscuela, null));
        } else {
            model.addAttribute("entrenamientos", java.util.Collections.emptyList());
        }

        model.addAttribute("canEdit", canEdit);
        model.addAttribute("isLider", isLider);

        return "lider/entrenamientos/Entrenamientos";
    }

    // ================================================================
    // FORMULARIO CREAR
    // ================================================================

    @GetMapping("/crear")
    public String crearForm(Model model) {
        try {
            try {
                model.addAttribute("categorias", categoriaService.listarCategoriasDelLider());
            } catch (RuntimeException e) {
                model.addAttribute("categorias", java.util.Collections.emptyList());
                model.addAttribute("error",
                        "No tienes una escuela asignada. Debes unirte a una para crear entrenamientos.");
            }
            model.addAttribute("ubicaciones", ubicacionRepository.findAll());
            model.addAttribute("entrenamiento", new EntrenamientoDTO());
            return "lider/entrenamientos/crearEntrenamiento";
        } catch (Exception e) {
            e.printStackTrace();
            model.addAttribute("entrenamientos", java.util.Collections.emptyList());
            model.addAttribute("warning", "ERROR INTERNO: " + e.getMessage());
            return "lider/entrenamientos/Entrenamientos";
        }
    }

    @PostMapping("/crear")
    public String crearSubmit(@jakarta.validation.Valid @ModelAttribute("entrenamiento") EntrenamientoDTO dto,
            org.springframework.validation.BindingResult result,
            Model model,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {

        User usuario = getUsuarioActual();
        Lider lider = (Lider) usuario;

        if (lider.getEscuela() == null) {
            redirectAttributes.addFlashAttribute("error",
                    "No tienes una escuela asignada. No se pudo crear el entrenamiento.");
            return "redirect:/entrenamientos/listar";
        }

        if (result.hasErrors()) {
            model.addAttribute("categorias", categoriaService.listarCategoriasDelLider());
            model.addAttribute("ubicaciones", ubicacionRepository.findAll());
            return "lider/entrenamientos/crearEntrenamiento";
        }

        dto.setIdLider(usuario.getIdUsuario());
        dto.setIdEscuela(lider.getEscuela().getIdEscuela());
        entrenamientoService.crearEntrenamiento(dto);

        redirectAttributes.addFlashAttribute("success", "Entrenamiento creado exitosamente.");
        return "redirect:/entrenamientos/listar";
    }

    @GetMapping("/editar/{id}")
    public String editarForm(@PathVariable Integer id, Model model,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        try {
            EntrenamientoDTO dto = entrenamientoService.obtenerPorId(id);
            if (dto == null) {
                redirectAttributes.addFlashAttribute("error", "El entrenamiento que intentas editar no existe.");
                return "redirect:/entrenamientos/listar";
            }

            try {
                model.addAttribute("categorias", categoriaService.listarCategoriasDelLider());
            } catch (RuntimeException e) {
                model.addAttribute("categorias", java.util.Collections.emptyList());
                // Don't error out hard here, just let them see the form (maybe they can't
                // change category but can edit other things?)
                // Or maybe we should warn them.
                model.addAttribute("warning",
                        "No se pudieron cargar las categorías. Verifica tu asignación a una escuela.");
            }

            model.addAttribute("ubicaciones", ubicacionRepository.findAll());
            model.addAttribute("entrenamiento", dto);
            return "lider/entrenamientos/EditarEntrenamiento";
        } catch (Exception e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("error",
                    "Ocurrió un error al cargar el entrenamiento: " + e.getMessage());
            return "redirect:/entrenamientos/listar";
        }
    }

    @PostMapping("/editar/{id}")
    public String editarSubmit(@PathVariable Integer id,
            @jakarta.validation.Valid @ModelAttribute("entrenamiento") EntrenamientoDTO dto,
            org.springframework.validation.BindingResult result,
            Model model,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {

        if (result.hasErrors()) {
            try {
                model.addAttribute("categorias", categoriaService.listarCategoriasDelLider());
            } catch (Exception e) {
                model.addAttribute("categorias", java.util.Collections.emptyList());
            }
            model.addAttribute("ubicaciones", ubicacionRepository.findAll());
            return "lider/entrenamientos/EditarEntrenamiento";
        }

        try {
            User usuario = getUsuarioActual();
            if (!(usuario instanceof Lider lider)) {
                redirectAttributes.addFlashAttribute("error", "No tienes permisos para editar entrenamientos.");
                return "redirect:/entrenamientos/listar";
            }

            if (lider.getEscuela() == null) {
                redirectAttributes.addFlashAttribute("error",
                        "No tienes una escuela asignada, no puedes editar entrenamientos.");
                return "redirect:/entrenamientos/listar";
            }

            dto.setIdLider(usuario.getIdUsuario());
            dto.setIdEscuela(lider.getEscuela().getIdEscuela());

            entrenamientoService.actualizarEntrenamiento(id, dto);

            redirectAttributes.addFlashAttribute("success", "Entrenamiento actualizado exitosamente.");
        } catch (Exception e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("error", "Error al actualizar: " + e.getMessage());
        }
        return "redirect:/entrenamientos/listar";
    }

    // ================================================================
    // ELIMINAR
    // ================================================================
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable Integer id,
            org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttributes) {
        try {
            entrenamientoService.eliminarEntrenamiento(id);
            redirectAttributes.addFlashAttribute("success", "Entrenamiento eliminado correctamente.");
        } catch (Exception e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("error", "No se pudo eliminar el entrenamiento: " + e.getMessage());
        }
        return "redirect:/entrenamientos/listar";
    }
}

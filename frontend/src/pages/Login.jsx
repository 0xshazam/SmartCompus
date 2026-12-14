import { API_BASE_URL } from '../api';
import React, { useState } from "react"
import { useNavigate } from "react-router-dom"
import {
  Container,
  Box,
  Typography,
  TextField,
  Button,
  Paper,
  InputAdornment,
  IconButton,
  Alert,
} from "@mui/material"
import { Visibility, VisibilityOff, School, LockOpen, ArrowBack } from "@mui/icons-material"

const EnhancedLogin = ({ onLogin }) => {
  const [showPassword, setShowPassword] = useState(false)
  const [email, setEmail] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState("")
  const [failures, setFailures] = useState(0)
  const [loading, setLoading] = useState(false)
  const navigate = useNavigate()

  const handleClickShowPassword = () => {
    setShowPassword(!showPassword)
  }

  const handleMouseDownPassword = (event) => {
    event.preventDefault()
  }

  const handleSubmit = async (e) => {
    e.preventDefault()

    setError("")
    try {
      setLoading(true)
      const response = await fetch(`${API_BASE_URL}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.trim(), password })
      })
      if (response.status === 401) {
        const attempts = failures + 1
        setFailures(attempts)
        setError(attempts >= 3
          ? "Trois tentatives ou plus ont échoué. Vérifiez votre adresse et votre mot de passe ou contactez l’administration."
          : "Adresse e-mail ou mot de passe incorrect.")
        return
      }
      if (!response.ok) {
        setError(response.status === 403
          ? "Accès refusé. Vérifiez que vous utilisez l’adresse localhost prévue pour cette application."
          : "Connexion impossible. Vérifiez les champs et réessayez.")
        return
      }
      const { token, email: address, authorities } = await response.json()
      const roles = authorities.map(auth => auth.authority)
      const role = roles.includes('ROLE_ADMIN') ? 'admin'
        : roles.includes('ROLE_PROFESSEUR') ? 'professor' : 'student'
      sessionStorage.setItem('token', token)
      onLogin({ email: address, name: address.split('@')[0], role })
      navigate('/' + role, { replace: true })
    } catch {
      setError("Le service de connexion est indisponible. Réessayez dans un instant.")
    } finally {
      setLoading(false)
    }
  }

  const handleBackToHome = () => {
    navigate('/')
  }

  return (
    <Box
      sx={{
        minHeight: "100vh",
        py: 10,
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        background: "linear-gradient(135deg, rgba(63, 81, 181, 0.9) 0%, rgba(0, 188, 212, 0.9) 100%)",
        position: "relative",
        overflow: "hidden",
      }}
    >
      <Box
        sx={{
          position: "absolute",
          top: 20,
          left: 20,
          zIndex: 20
        }}
      >
        <Button
          variant="contained"
          color="primary"
          startIcon={<ArrowBack />}
          onClick={handleBackToHome}
          sx={{
            backgroundColor: 'rgba(255,255,255,0.2)',
            '&:hover': {
              backgroundColor: 'rgba(255,255,255,0.3)',
            }
          }}
        >
          Retour
        </Button>
      </Box>

      <Box
        sx={{
          position: "absolute",
          top: { xs: "-15%", md: "-10%" },
          left: { xs: "-15%", md: "-5%" },
          width: { xs: "200px", md: "300px" },
          height: { xs: "200px", md: "300px" },
          background: "rgba(255, 255, 255, 0.1)",
          borderRadius: "50%",
          transform: "rotate(45deg)",
          display: { xs: "none", sm: "block" }
        }}
      />
      <Box
        sx={{
          position: "absolute",
          bottom: { xs: "-15%", md: "-10%" },
          right: { xs: "-15%", md: "-5%" },
          width: { xs: "150px", md: "250px" },
          height: { xs: "150px", md: "250px" },
          background: "rgba(255, 255, 255, 0.1)",
          borderRadius: "50%",
          transform: "rotate(-45deg)",
          display: { xs: "none", sm: "block" }
        }}
      />

      <Container maxWidth="lg">
        <Paper
          elevation={20}
          sx={{
            display: "flex",
            flexDirection: { xs: "column", md: "row" },
            borderRadius: 4,
            overflow: "hidden",
            boxShadow: "0 20px 60px rgba(0, 0, 0, 0.2)",
            maxWidth: { xs: "100%", sm: "600px", md: "900px" },
            margin: "0 auto",
          }}
        >
          <Box
            sx={{
              width: { xs: "100%", md: "50%" },
              height: { xs: "250px", md: "auto" },
              background: "linear-gradient(145deg, #274b8b, #238ba0)",
              backgroundSize: "cover",
              backgroundPosition: "center",
              position: "relative",
              "&::after": {
                content: '""',
                position: "absolute",
                top: 0,
                left: 0,
                right: 0,
                bottom: 0,
                background: "linear-gradient(135deg, rgba(63, 81, 181, 0.7) 0%, rgba(0, 188, 212, 0.7) 100%)",
              }
            }}
          >
            <Box
              sx={{
                position: "absolute",
                top: "50%",
                left: "50%",
                transform: "translate(-50%, -50%)",
                textAlign: "center",
                color: "white",
                zIndex: 10,
                width: "100%",
                px: 2
              }}
            >
              <School sx={{ fontSize: { xs: 60, md: 100 }, color: "white", mb: 2 }} />
              <Typography
                variant="h3"
                fontWeight="bold"
                gutterBottom
                sx={{ fontSize: { xs: "1.8rem", md: "2.5rem" } }}
              >
                SmartCampus
              </Typography>
              <Typography
                variant="subtitle1"
                sx={{ fontSize: { xs: "0.9rem", md: "1rem" } }}
              >
                Les services de votre campus
              </Typography>
            </Box>
          </Box>

          <Box
            sx={{
              width: { xs: "100%", md: "50%" },
              p: { xs: 3, md: 4 },
              display: "flex",
              flexDirection: "column",
              justifyContent: "center",
              background: "white",
            }}
          >
            <Box sx={{ textAlign: "center", mb: 3 }}>
              <LockOpen color="primary" sx={{ fontSize: { xs: 40, md: 50 }, mb: 1 }} />
              <Typography
                variant="h4"
                component="h1"
                fontWeight="bold"
                gutterBottom
                sx={{ fontSize: { xs: "1.5rem", md: "2rem" } }}
              >
                Connexion
              </Typography>
              <Typography
                variant="body1"
                color="text.secondary"
                sx={{ fontSize: { xs: "0.9rem", md: "1rem" } }}
              >
                Accédez à votre espace SmartCampus
              </Typography>
            </Box>

            <Box component="form" onSubmit={handleSubmit}>
              <TextField
                margin="normal"
                required
                fullWidth
                id="email"
                label="Adresse e-mail"
                type="email"
                name="email"
                autoComplete="email"
                autoFocus
                value={email}
                onChange={e => { setEmail(e.target.value); setFailures(0); setError("") }}
                sx={{ mb: 2 }}
              />
              <TextField
                margin="normal"
                required
                fullWidth
                name="password"
                label="Mot de passe"
                type={showPassword ? "text" : "password"}
                id="password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                sx={{ mb: 2 }}
                InputProps={{
                  endAdornment: (
                    <InputAdornment position="end">
                      <IconButton
                        aria-label={showPassword ? 'Masquer le mot de passe' : 'Afficher le mot de passe'}
                        onClick={handleClickShowPassword}
                        onMouseDown={handleMouseDownPassword}
                        edge="end"
                      >
                        {showPassword ? <VisibilityOff /> : <Visibility />}
                      </IconButton>
                    </InputAdornment>
                  ),
                }}
              />
              {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
              <Button
                type="submit"
                fullWidth
                variant="contained"
                disabled={loading}
                sx={{
                  py: 1.5,
                  borderRadius: 2,
                  background: "linear-gradient(135deg, #3f51b5 0%, #00bcd4 100%)",
                  '&:hover': {
                    background: "linear-gradient(135deg, #3f51b5 50%, #00bcd4 100%)"
                  },
                  fontSize: { xs: "0.9rem", md: "1rem" }
                }}
              >
                {loading ? 'Connexion…' : 'Se connecter'}
              </Button>
            </Box>
          </Box>
        </Paper>
      </Container>

    </Box>
  )
}

export default EnhancedLogin
